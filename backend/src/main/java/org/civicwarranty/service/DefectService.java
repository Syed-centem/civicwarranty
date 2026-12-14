package org.civicwarranty.service;

import org.civicwarranty.config.AppProperties;
import org.civicwarranty.controller.ApiException;
import org.civicwarranty.domain.*;
import org.civicwarranty.repository.*;
import org.locationtech.jts.geom.Point;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class DefectService {

    private static final Map<DefectState, Set<DefectState>> ALLOWED_TRANSITIONS = Map.of(
            DefectState.LOCKED, Set.of(DefectState.FREEZE_ACTIVE),
            DefectState.FREEZE_ACTIVE, Set.of(DefectState.NOTICE_ISSUED),
            DefectState.NOTICE_ISSUED, Set.of(DefectState.JOINT_INSPECTION_LOGGED, DefectState.ESCALATED_PENALTY),
            DefectState.JOINT_INSPECTION_LOGGED, Set.of(DefectState.REPAIR_SUBMITTED, DefectState.ESCALATED_PENALTY),
            DefectState.REPAIR_SUBMITTED, Set.of(DefectState.VERIFIED_RELEASE, DefectState.ESCALATED_PENALTY),
            DefectState.VERIFIED_RELEASE, Set.of(),
            DefectState.ESCALATED_PENALTY, Set.of()
    );

    private final DefectTicketRepository ticketRepository;
    private final DefectConfirmationRepository confirmationRepository;
    private final AssetRepository assetRepository;
    private final UtilityPermitRepository permitRepository;
    private final SandboxSessionRepository sandboxSessionRepository;
    private final ContractRuleService contractRuleService;
    private final GeometryUtils geometryUtils;
    private final StorageService storageService;
    private final EmailNotificationService emailService;
    private final DscSigningService dscSigningService;
    private final AuditChainService auditChainService;
    private final AppProperties props;

    public DefectService(DefectTicketRepository ticketRepository,
                         DefectConfirmationRepository confirmationRepository,
                         AssetRepository assetRepository,
                         UtilityPermitRepository permitRepository,
                         SandboxSessionRepository sandboxSessionRepository,
                         ContractRuleService contractRuleService,
                         GeometryUtils geometryUtils,
                         StorageService storageService,
                         EmailNotificationService emailService,
                         DscSigningService dscSigningService,
                         AuditChainService auditChainService,
                         AppProperties props) {
        this.ticketRepository = ticketRepository;
        this.confirmationRepository = confirmationRepository;
        this.assetRepository = assetRepository;
        this.permitRepository = permitRepository;
        this.sandboxSessionRepository = sandboxSessionRepository;
        this.contractRuleService = contractRuleService;
        this.geometryUtils = geometryUtils;
        this.storageService = storageService;
        this.emailService = emailService;
        this.dscSigningService = dscSigningService;
        this.auditChainService = auditChainService;
        this.props = props;
    }

    @Transactional
    public IntakeResult submitDefect(WorkspaceScope scope,
                                     String sessionId,
                                     String assetCode,
                                     double lat,
                                     double lng,
                                     Double accuracyMeters,
                                     String title,
                                     String description,
                                     String languageCode,
                                     String reporterName,
                                     String reporterContact,
                                     String clientSha256,
                                     MultipartFile photo) {
        GeometryUtils.validateLatLng(lat, lng);
        String pointWkt = geometryUtils.toPointWkt(lat, lng);
        Point point = geometryUtils.createPoint(lat, lng);

        Asset asset = resolveAsset(scope, sessionId, assetCode, pointWkt);
        String photoKey = null;
        String serverSha256 = null;
        if (photo != null && !photo.isEmpty()) {
            StorageService.StoredObject stored = storageService.uploadEvidence(
                    scope, sessionId, "defects", photo, clientSha256);
            photoKey = stored.objectKey();
            serverSha256 = stored.sha256();
        }

        // Spatial deduplication within configurable radius (default 35m) on the same asset
        Optional<DefectTicket> parentOpt = ticketRepository.findNearbyParentTicket(
                scope.name(), sessionId, asset.getId(), pointWkt, props.getDedupRadiusMeters());

        if (parentOpt.isPresent()) {
            DefectTicket parent = parentOpt.get();
            parent.setConfirmationCount(parent.getConfirmationCount() + 1);
            DefectTicket savedParent = ticketRepository.save(parent);

            DefectConfirmation conf = new DefectConfirmation();
            conf.assignScope(scope, sessionId);
            conf.setTicketId(savedParent.getId());
            conf.setLocation(point);
            conf.setGpsAccuracyMeters(accuracyMeters);
            conf.setDescription(description);
            conf.setPhotoObjectKey(photoKey);
            conf.setPhotoSha256(serverSha256);
            conf.setClientSha256(clientSha256);
            conf.setReporterName(reporterName);
            conf.setReporterContact(reporterContact);
            confirmationRepository.save(conf);

            auditChainService.appendEvent(scope, sessionId, "DEFECT_TICKET", String.valueOf(savedParent.getId()),
                    "DEFECT_DEDUPLICATED_CONFIRMATION",
                    reporterName != null && !reporterName.isBlank() ? reporterName : "citizen",
                    "CITIZEN",
                    Map.of("ticketCode", savedParent.getTicketCode(),
                            "confirmationCount", savedParent.getConfirmationCount(),
                            "radiusMeters", props.getDedupRadiusMeters()));
            return new IntakeResult(true, savedParent.getConfirmationCount(), toDto(savedParent, false));
        }

        DefectTicket ticket = new DefectTicket();
        ticket.assignScope(scope, sessionId);
        ticket.setTicketCode("DEF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        ticket.setAssetId(asset.getId());
        ticket.setTitle(title);
        ticket.setDescription(description);
        ticket.setLanguageCode(languageCode != null ? languageCode : "en");
        ticket.setLocation(point);
        ticket.setGpsAccuracyMeters(accuracyMeters);
        ticket.setPhotoObjectKey(photoKey);
        ticket.setPhotoSha256(serverSha256);
        ticket.setClientSha256(clientSha256);
        ticket.setReporterName(reporterName);
        ticket.setReporterContact(reporterContact);
        ticket.setState(DefectState.LOCKED);

        // Auto-run utility cut overlap check on intake
        AttributionCheckResult attr = evaluateUtilityCut(scope, sessionId, pointWkt, LocalDate.now());
        ticket.setAttribution(attr.attribution());
        ticket.setIntersectingPermitId(attr.permitId());

        DefectTicket saved = ticketRepository.save(ticket);
        auditChainService.appendEvent(scope, sessionId, "DEFECT_TICKET", String.valueOf(saved.getId()),
                "DEFECT_CREATED",
                reporterName != null && !reporterName.isBlank() ? reporterName : "citizen",
                "CITIZEN",
                Map.of("ticketCode", saved.getTicketCode(), "assetCode", asset.getAssetCode(),
                        "attribution", saved.getAttribution().name()));

        return new IntakeResult(false, 1, toDto(saved, false));
    }

    @Transactional
    public TicketDto checkUtilityOverlap(WorkspaceScope scope, String sessionId, Long ticketId, String actorEmail, String actorRole) {
        DefectTicket ticket = getTicketOrThrow(scope, sessionId, ticketId);
        String wkt = geometryUtils.toPointWkt(
                geometryUtils.extractLat(ticket.getLocation()),
                geometryUtils.extractLng(ticket.getLocation()));
        AttributionCheckResult res = evaluateUtilityCut(scope, sessionId, wkt, LocalDate.now());
        ticket.setAttribution(res.attribution());
        ticket.setIntersectingPermitId(res.permitId());
        DefectTicket saved = ticketRepository.save(ticket);

        auditChainService.appendEvent(scope, sessionId, "DEFECT_TICKET", String.valueOf(saved.getId()),
                "UTILITY_CUT_CHECKED", actorEmail, actorRole,
                Map.of("attribution", saved.getAttribution().name(),
                        "permitId", res.permitId() != null ? res.permitId() : 0L));
        return toDto(saved, true);
    }

    @Transactional
    public TicketDto overrideAttribution(WorkspaceScope scope,
                                         String sessionId,
                                         Long ticketId,
                                         DefectAttribution newAttribution,
                                         Long permitId,
                                         String reasonCode,
                                         String notes,
                                         User actor) {
        if (reasonCode == null || reasonCode.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Mandatory reasonCode is required for utility-cut override");
        }
        if (newAttribution == DefectAttribution.THIRD_PARTY_CUT && permitId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "permitId is required when attributing defect to THIRD_PARTY_CUT");
        }
        DefectTicket ticket = getTicketOrThrow(scope, sessionId, ticketId);
        if (permitId != null) {
            permitRepository.findByIdInScope(permitId, scope, sessionId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Utility permit not found in scope: " + permitId));
        }

        ticket.setAttribution(newAttribution);
        ticket.setIntersectingPermitId(permitId);
        ticket.setOverrideReasonCode(reasonCode.trim());
        ticket.setOverrideNotes(notes);
        DefectTicket saved = ticketRepository.save(ticket);

        auditChainService.appendEvent(scope, sessionId, "DEFECT_TICKET", String.valueOf(saved.getId()),
                "ATTRIBUTION_OVERRIDDEN",
                actor != null ? actor.getEmail() : "sandbox-engineer",
                actor != null ? actor.getRole().getName().name() : "ENGINEER",
                Map.of("attribution", newAttribution.name(), "permitId", permitId != null ? permitId : 0L,
                        "reasonCode", reasonCode));
        return toDto(saved, true);
    }

    @Transactional
    public TicketDto freezeRetention(WorkspaceScope scope, String sessionId, Long ticketId, String actorEmail, String actorRole) {
        DefectTicket ticket = getTicketOrThrow(scope, sessionId, ticketId);
        Asset asset = getAssetOrThrow(scope, sessionId, ticket.getAssetId());
        validateTransition(ticket.getState(), DefectState.FREEZE_ACTIVE);

        GovernanceMode mode = contractRuleService.getGovernanceMode(asset.getDepartmentCode());
        ticket.setState(DefectState.FREEZE_ACTIVE);
        DefectTicket saved = ticketRepository.save(ticket);

        if (mode == GovernanceMode.ENFORCED_LOCK) {
            asset.setRetentionStatus("FREEZE_ACTIVE");
            assetRepository.save(asset);
        }

        auditChainService.appendEvent(scope, sessionId, "DEFECT_TICKET", String.valueOf(saved.getId()),
                "RETENTION_FREEZE_ACTIVATED", actorEmail, actorRole,
                Map.of("governanceMode", mode.name(), "assetCode", asset.getAssetCode()));
        return toDto(saved, true);
    }

    @Transactional
    public TicketDto issueNotice(WorkspaceScope scope,
                                 String sessionId,
                                 Long ticketId,
                                 int noticeWindowDays,
                                 String actorEmail,
                                 String actorRole) {
        if (noticeWindowDays < 14 || noticeWindowDays > 28) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Notice window must be between 14 and 28 days");
        }
        DefectTicket ticket = getTicketOrThrow(scope, sessionId, ticketId);
        Asset asset = getAssetOrThrow(scope, sessionId, ticket.getAssetId());
        validateTransition(ticket.getState(), DefectState.NOTICE_ISSUED);

        Instant now = Instant.now();
        ticket.setState(DefectState.NOTICE_ISSUED);
        ticket.setNoticeWindowDays(noticeWindowDays);
        ticket.setNoticeIssuedAt(now);
        ticket.setNoticeDueAt(now.plus(noticeWindowDays, ChronoUnit.DAYS));
        DefectTicket saved = ticketRepository.save(ticket);

        String sandboxTarget = resolveSandboxTargetEmail(scope, sessionId);
        String subject = "Formal DLP Defect Notice: " + saved.getTicketCode() + " (" + asset.getAssetCode() + ")";
        String body = "Formal Defects Liability Notice\n"
                + "Ticket: " + saved.getTicketCode() + "\n"
                + "Asset: " + asset.getAssetCode() + " - " + asset.getName() + "\n"
                + "Contractor: " + asset.getContractorName() + " (" + asset.getContractorRegNo() + ")\n"
                + "Attribution: " + saved.getAttribution() + "\n"
                + "Rectification Window: " + noticeWindowDays + " days (Due: " + saved.getNoticeDueAt() + ")\n"
                + "Locked Retention at Risk: INR " + asset.getLockedRetentionInr() + "\n\n"
                + "Defect Summary: " + saved.getTitle() + " - " + saved.getDescription();
        emailService.sendScopedNotice(scope, sandboxTarget, asset.getContractorEmail(), subject, body);

        auditChainService.appendEvent(scope, sessionId, "DEFECT_TICKET", String.valueOf(saved.getId()),
                "NOTICE_ISSUED", actorEmail, actorRole,
                Map.of("noticeWindowDays", noticeWindowDays, "ticketCode", saved.getTicketCode()));
        return toDto(saved, true);
    }

    @Transactional
    public TicketDto logJointInspection(WorkspaceScope scope,
                                        String sessionId,
                                        Long ticketId,
                                        String notes,
                                        String actorEmail,
                                        String actorRole) {
        DefectTicket ticket = getTicketOrThrow(scope, sessionId, ticketId);
        validateTransition(ticket.getState(), DefectState.JOINT_INSPECTION_LOGGED);
        ticket.setState(DefectState.JOINT_INSPECTION_LOGGED);
        ticket.setJointInspectionNotes(notes);
        ticket.setJointInspectionAt(Instant.now());
        DefectTicket saved = ticketRepository.save(ticket);

        auditChainService.appendEvent(scope, sessionId, "DEFECT_TICKET", String.valueOf(saved.getId()),
                "JOINT_INSPECTION_LOGGED", actorEmail, actorRole,
                Map.of("ticketCode", saved.getTicketCode()));
        return toDto(saved, true);
    }

    @Transactional
    public TicketDto submitRepair(WorkspaceScope scope,
                                  String sessionId,
                                  Long ticketId,
                                  double repairLat,
                                  double repairLng,
                                  String clientSha256,
                                  MultipartFile repairPhoto,
                                  String actorEmail,
                                  String actorRole) {
        GeometryUtils.validateLatLng(repairLat, repairLng);
        DefectTicket ticket = getTicketOrThrow(scope, sessionId, ticketId);
        validateTransition(ticket.getState(), DefectState.REPAIR_SUBMITTED);

        String repairWkt = geometryUtils.toPointWkt(repairLat, repairLng);
        Double distanceMeters = ticketRepository.computeRepairDistanceMeters(
                ticket.getId(), scope.name(), sessionId, repairWkt);
        double maxDistance = props.getRepairGeofenceMeters();
        if (distanceMeters == null || distanceMeters > maxDistance) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                    String.format(Locale.ROOT,
                            "Repair photo rejected: submitted location is %.1fm from parent defect ticket (max %.1fm allowed)",
                            distanceMeters != null ? distanceMeters : -1.0, maxDistance));
        }

        StorageService.StoredObject stored = storageService.uploadEvidence(
                scope, sessionId, "repairs", repairPhoto, clientSha256);

        ticket.setState(DefectState.REPAIR_SUBMITTED);
        ticket.setRepairPhotoObjectKey(stored.objectKey());
        ticket.setRepairPhotoSha256(stored.sha256());
        ticket.setRepairLat(repairLat);
        ticket.setRepairLng(repairLng);
        ticket.setRepairSubmittedAt(Instant.now());
        DefectTicket saved = ticketRepository.save(ticket);

        auditChainService.appendEvent(scope, sessionId, "DEFECT_TICKET", String.valueOf(saved.getId()),
                "REPAIR_SUBMITTED", actorEmail, actorRole,
                Map.of("ticketCode", saved.getTicketCode(), "distanceMeters", Math.round(distanceMeters * 10.0) / 10.0,
                        "repairSha256", stored.sha256()));
        return toDto(saved, true);
    }

    @Transactional
    public TicketDto verifyRepairAndSignOff(WorkspaceScope scope,
                                            String sessionId,
                                            Long ticketId,
                                            Long actorUserId,
                                            String actorEmail,
                                            String actorRole) {
        DefectTicket ticket = getTicketOrThrow(scope, sessionId, ticketId);
        Asset asset = getAssetOrThrow(scope, sessionId, ticket.getAssetId());
        validateTransition(ticket.getState(), DefectState.VERIFIED_RELEASE);

        String canonicalPayload = String.join("|",
                scope.name(),
                ticket.getTicketCode(),
                asset.getAssetCode(),
                ticket.getRepairPhotoSha256() != null ? ticket.getRepairPhotoSha256() : "NO_PHOTO",
                String.valueOf(ticket.getRepairLat()),
                String.valueOf(ticket.getRepairLng()));
        DscSignature sig = dscSigningService.signAndStore(
                scope, sessionId, "DEFECT_REPAIR_SIGNOFF", ticket.getId(), canonicalPayload, actorUserId);

        ticket.setState(DefectState.VERIFIED_RELEASE);
        ticket.setVerifiedByUserId(actorUserId);
        ticket.setVerifiedAt(Instant.now());
        ticket.setDscSignatureId(sig.getId());
        DefectTicket saved = ticketRepository.save(ticket);

        if (ticketRepository.countActiveBlockingTickets(asset.getId(), scope.name(), sessionId) == 0
                && "FREEZE_ACTIVE".equals(asset.getRetentionStatus())) {
            asset.setRetentionStatus("LOCKED");
            assetRepository.save(asset);
        }

        auditChainService.appendEvent(scope, sessionId, "DEFECT_TICKET", String.valueOf(saved.getId()),
                "REPAIR_VERIFIED_DSC_SIGNED", actorEmail, actorRole,
                Map.of("ticketCode", saved.getTicketCode(), "dscSignatureId", sig.getId(),
                        "certificateSerial", sig.getCertificateSerial()));
        return toDto(saved, true);
    }

    @Transactional
    public TicketDto escalatePenalty(WorkspaceScope scope,
                                     String sessionId,
                                     Long ticketId,
                                     BigDecimal thirdPartyEstimateInr,
                                     BigDecimal overheadPenaltyPct,
                                     boolean forceTimeoutForTest,
                                     String actorEmail,
                                     String actorRole) {
        DefectTicket ticket = getTicketOrThrow(scope, sessionId, ticketId);
        Asset asset = getAssetOrThrow(scope, sessionId, ticket.getAssetId());
        validateTransition(ticket.getState(), DefectState.ESCALATED_PENALTY);

        if (!forceTimeoutForTest && ticket.getNoticeDueAt() != null && Instant.now().isBefore(ticket.getNoticeDueAt())) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Cannot escalate prior to notice deadline: " + ticket.getNoticeDueAt());
        }

        BigDecimal pct = overheadPenaltyPct != null ? overheadPenaltyPct : new BigDecimal("15.00");
        BigDecimal totalRecovery = thirdPartyEstimateInr.multiply(
                BigDecimal.ONE.add(pct.divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP)))
                .setScale(2, RoundingMode.HALF_UP);

        ticket.setState(DefectState.ESCALATED_PENALTY);
        ticket.setRectificationCostInr(totalRecovery);
        DefectTicket saved = ticketRepository.save(ticket);

        // Recover cost from contractor locked retention
        BigDecimal deducted = totalRecovery.min(asset.getLockedRetentionInr());
        asset.setLockedRetentionInr(asset.getLockedRetentionInr().subtract(deducted));
        asset.setRetentionStatus("PENALTY_DEDUCTED");
        assetRepository.save(asset);

        auditChainService.appendEvent(scope, sessionId, "DEFECT_TICKET", String.valueOf(saved.getId()),
                "ESCALATED_PENALTY", actorEmail, actorRole,
                Map.of("ticketCode", saved.getTicketCode(), "rectificationRecoveryInr", totalRecovery,
                        "deductedFromRetentionInr", deducted));
        return toDto(saved, true);
    }

    public List<TicketDto> listTickets(WorkspaceScope scope, String sessionId, boolean includeReporterContact) {
        return ticketRepository.findAllInScope(scope, sessionId).stream()
                .map(t -> toDto(t, includeReporterContact))
                .toList();
    }

    public TicketDto getTicket(WorkspaceScope scope, String sessionId, Long ticketId, boolean includeReporterContact) {
        return toDto(getTicketOrThrow(scope, sessionId, ticketId), includeReporterContact);
    }

    private Asset resolveAsset(WorkspaceScope scope, String sessionId, String assetCode, String pointWkt) {
        if (assetCode != null && !assetCode.isBlank()) {
            return assetRepository.findByAssetCodeInScope(assetCode.trim(), scope, sessionId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Asset not found: " + assetCode));
        }
        List<Asset> nearby = assetRepository.findNearbyInScope(scope.name(), sessionId, pointWkt, 150.0);
        if (nearby.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "No registered DLP asset found within 150m of GPS coordinates");
        }
        return nearby.get(0);
    }

    private AttributionCheckResult evaluateUtilityCut(WorkspaceScope scope, String sessionId, String pointWkt, LocalDate date) {
        List<UtilityPermit> permits = permitRepository.findActiveIntersectingPermits(
                scope.name(), sessionId, pointWkt, date);
        if (!permits.isEmpty()) {
            return new AttributionCheckResult(DefectAttribution.THIRD_PARTY_CUT, permits.get(0).getId());
        }
        return new AttributionCheckResult(DefectAttribution.CONTRACTOR_DLP, null);
    }

    private void validateTransition(DefectState current, DefectState next) {
        Set<DefectState> allowed = ALLOWED_TRANSITIONS.getOrDefault(current, Set.of());
        if (!allowed.contains(next)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Illegal state transition from " + current + " to " + next);
        }
    }

    private DefectTicket getTicketOrThrow(WorkspaceScope scope, String sessionId, Long id) {
        return ticketRepository.findByIdInScope(id, scope, sessionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Defect ticket not found: " + id));
    }

    private Asset getAssetOrThrow(WorkspaceScope scope, String sessionId, Long id) {
        return assetRepository.findByIdInScope(id, scope, sessionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Asset not found: " + id));
    }

    private String resolveSandboxTargetEmail(WorkspaceScope scope, String sessionId) {
        if (scope != WorkspaceScope.SANDBOX || sessionId == null) return null;
        return sandboxSessionRepository.findById(sessionId)
                .map(SandboxSession::getTargetEmail)
                .orElse(props.getMail().getSandboxDefaultEmail());
    }

    private TicketDto toDto(DefectTicket t, boolean includeReporterContact) {
        return new TicketDto(
                t.getId(),
                t.getTicketCode(),
                t.getAssetId(),
                t.getTitle(),
                t.getDescription(),
                t.getLanguageCode(),
                geometryUtils.extractLat(t.getLocation()),
                geometryUtils.extractLng(t.getLocation()),
                t.getGpsAccuracyMeters(),
                t.getPhotoObjectKey(),
                t.getPhotoSha256(),
                includeReporterContact ? t.getReporterName() : null,
                includeReporterContact ? t.getReporterContact() : null,
                t.getAttribution().name(),
                t.getIntersectingPermitId(),
                t.getOverrideReasonCode(),
                t.getState().name(),
                t.getNoticeWindowDays(),
                t.getNoticeIssuedAt(),
                t.getNoticeDueAt(),
                t.getJointInspectionNotes(),
                t.getRepairPhotoObjectKey(),
                t.getRepairPhotoSha256(),
                t.getRepairLat(),
                t.getRepairLng(),
                t.getRectificationCostInr(),
                t.getConfirmationCount(),
                t.getDscSignatureId(),
                t.getWorkspaceScope().name(),
                t.getCreatedAt()
        );
    }

    private record AttributionCheckResult(DefectAttribution attribution, Long permitId) {}

    public record IntakeResult(boolean deduplicated, int confirmationCount, TicketDto ticket) {}

    public record TicketDto(
            Long id,
            String ticketCode,
            Long assetId,
            String title,
            String description,
            String languageCode,
            double lat,
            double lng,
            Double gpsAccuracyMeters,
            String photoObjectKey,
            String photoSha256,
            String reporterName,
            String reporterContact,
            String attribution,
            Long intersectingPermitId,
            String overrideReasonCode,
            String state,
            int noticeWindowDays,
            Instant noticeIssuedAt,
            Instant noticeDueAt,
            String jointInspectionNotes,
            String repairPhotoObjectKey,
            String repairPhotoSha256,
            Double repairLat,
            Double repairLng,
            BigDecimal rectificationCostInr,
            int confirmationCount,
            Long dscSignatureId,
            String workspaceScope,
            Instant createdAt
    ) {}
}
