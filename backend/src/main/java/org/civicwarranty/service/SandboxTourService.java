package org.civicwarranty.service;

import org.civicwarranty.config.AppProperties;
import org.civicwarranty.controller.ApiException;
import org.civicwarranty.domain.*;
import org.civicwarranty.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class SandboxTourService {

    private final SandboxSessionRepository sessionRepository;
    private final AssetService assetService;
    private final RetentionLedgerService ledgerService;
    private final UtilityPermitService permitService;
    private final DefectTicketRepository ticketRepository;
    private final DefectConfirmationRepository confirmationRepository;
    private final RetentionReleaseRepository releaseRepository;
    private final RaBillRepository raBillRepository;
    private final BankGuaranteeRepository bgRepository;
    private final UtilityPermitRepository permitRepository;
    private final AssetRepository assetRepository;
    private final DscSignatureRepository dscRepository;
    private final ExpiryAlertLogRepository alertLogRepository;
    private final AuditEventRepository auditEventRepository;
    private final AuditChainService auditChainService;
    private final StorageService storageService;
    private final AppProperties props;

    public SandboxTourService(SandboxSessionRepository sessionRepository,
                              AssetService assetService,
                              RetentionLedgerService ledgerService,
                              UtilityPermitService permitService,
                              DefectTicketRepository ticketRepository,
                              DefectConfirmationRepository confirmationRepository,
                              RetentionReleaseRepository releaseRepository,
                              RaBillRepository raBillRepository,
                              BankGuaranteeRepository bgRepository,
                              UtilityPermitRepository permitRepository,
                              AssetRepository assetRepository,
                              DscSignatureRepository dscRepository,
                              ExpiryAlertLogRepository alertLogRepository,
                              AuditEventRepository auditEventRepository,
                              AuditChainService auditChainService,
                              StorageService storageService,
                              AppProperties props) {
        this.sessionRepository = sessionRepository;
        this.assetService = assetService;
        this.ledgerService = ledgerService;
        this.permitService = permitService;
        this.ticketRepository = ticketRepository;
        this.confirmationRepository = confirmationRepository;
        this.releaseRepository = releaseRepository;
        this.raBillRepository = raBillRepository;
        this.bgRepository = bgRepository;
        this.permitRepository = permitRepository;
        this.assetRepository = assetRepository;
        this.dscRepository = dscRepository;
        this.alertLogRepository = alertLogRepository;
        this.auditEventRepository = auditEventRepository;
        this.auditChainService = auditChainService;
        this.storageService = storageService;
        this.props = props;
    }

    @Transactional
    public SandboxSessionState createSession(String targetEmail) {
        String sessionId = "sbx-" + UUID.randomUUID().toString().substring(0, 12);
        String effectiveEmail = (targetEmail != null && !targetEmail.isBlank())
                ? targetEmail.trim()
                : props.getMail().getSandboxDefaultEmail();

        SandboxSession session = new SandboxSession();
        session.setId(sessionId);
        session.setTargetEmail(effectiveEmail);
        session.setCurrentStep(1);
        session.setActiveRoleLens("CITIZEN");
        session.setExpiresAt(Instant.now().plus(24, ChronoUnit.HOURS));
        sessionRepository.save(session);

        // Seed isolated SANDBOX sample assets (MG Road & Indiranagar Storm Drain in Bengaluru)
        Asset road = assetService.createAsset(
                WorkspaceScope.SANDBOX,
                sessionId,
                new AssetService.CreateAssetCommand(
                        "SBX-RD-001",
                        "MG Road Asphalt Carriageway (Sandbox Sample)",
                        AssetType.ROAD,
                        "PWD_ROADS",
                        "WARD-090",
                        "EAST-ZONE",
                        "Deccan InfraBuild Pvt Ltd",
                        "KA-PWD-8821",
                        effectiveEmail,
                        "PMGSY_5YR",
                        new BigDecimal("45000000.00"),
                        new BigDecimal("2.400"),
                        """
                        {"type":"Polygon","coordinates":[[[77.6040,12.9745],[77.6120,12.9745],[77.6120,12.9765],[77.6040,12.9765],[77.6040,12.9745]]]}
                        """,
                        LocalDate.now().minusMonths(8),
                        null,
                        false,
                        null,
                        null,
                        new BigDecimal("5.00"),
                        BigDecimal.ZERO
                ),
                null,
                "sandbox-seeder",
                "AUDITOR"
        );

        Asset drain = assetService.createAsset(
                WorkspaceScope.SANDBOX,
                sessionId,
                new AssetService.CreateAssetCommand(
                        "SBX-DR-002",
                        "Indiranagar 100ft Stormwater Drain (Sandbox Sample)",
                        AssetType.DRAIN,
                        "MUNICIPAL_DRAINS",
                        "WARD-080",
                        "EAST-ZONE",
                        "Kaveri Civil Works LLP",
                        "KA-BBMP-3304",
                        effectiveEmail,
                        "CPWD_GCC_2023",
                        new BigDecimal("950000.00"),
                        new BigDecimal("0.850"),
                        """
                        {"type":"Polygon","coordinates":[[[77.6380,12.9700],[77.6430,12.9700],[77.6430,12.9720],[77.6380,12.9720],[77.6380,12.9700]]]}
                        """,
                        LocalDate.now().minusMonths(2),
                        null,
                        false,
                        null,
                        null,
                        new BigDecimal("5.00"),
                        BigDecimal.ZERO
                ),
                null,
                "sandbox-seeder",
                "AUDITOR"
        );

        // Seed RA Bills and Bank Guarantee on Road Asset
        ledgerService.recordRaBill(WorkspaceScope.SANDBOX, sessionId, road.getId(),
                "RA-01-SBX", LocalDate.now().minusMonths(9),
                new BigDecimal("25000000.00"), new BigDecimal("5.00"),
                new BigDecimal("500000.00"), new BigDecimal("500000.00"),
                "TRANCHE_1", "sandbox-seeder", "ENGINEER");
        ledgerService.recordRaBill(WorkspaceScope.SANDBOX, sessionId, road.getId(),
                "RA-02-SBX", LocalDate.now().minusMonths(8),
                new BigDecimal("20000000.00"), new BigDecimal("5.00"),
                new BigDecimal("400000.00"), new BigDecimal("400000.00"),
                "TRANCHE_2", "sandbox-seeder", "ENGINEER");

        ledgerService.registerBankGuarantee(WorkspaceScope.SANDBOX, sessionId, road.getId(),
                "BG-SBI-2026-991", "State Bank of India", new BigDecimal("2250000.00"),
                LocalDate.now().minusMonths(8), road.getWorkmanshipDlpExpiry().plusDays(45),
                "PERFORMANCE_DLP", "sandbox-seeder", "ENGINEER");

        // Seed an active utility excavation permit intersecting the east tip of the drain (not the main road center)
        permitService.createPermit(
                WorkspaceScope.SANDBOX,
                sessionId,
                "UP-BESCOM-2026-44",
                "BESCOM Underground Power Trenching",
                "POWER",
                """
                {"type":"Polygon","coordinates":[[[77.6400,12.9705],[77.6425,12.9705],[77.6425,12.9718],[77.6400,12.9718],[77.6400,12.9705]]]}
                """,
                LocalDate.now().minusDays(10),
                LocalDate.now().plusDays(20),
                "sandbox-seeder",
                "ENGINEER"
        );

        auditChainService.appendEvent(WorkspaceScope.SANDBOX, sessionId, "SANDBOX_SESSION", sessionId,
                "SANDBOX_PROVISIONED", "system", "SYSTEM",
                Map.of("assetsSeeded", List.of(road.getAssetCode(), drain.getAssetCode()),
                        "targetEmail", effectiveEmail));

        return getSessionState(sessionId);
    }

    public SandboxSession requireSession(String sessionId) {
        return sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Sandbox session not found: " + sessionId));
    }

    @Transactional
    public SandboxSession updateProgress(String sessionId, int step, String roleLens) {
        SandboxSession session = requireSession(sessionId);
        session.setCurrentStep(Math.max(1, Math.min(6, step)));
        if (roleLens != null && !roleLens.isBlank()) {
            session.setActiveRoleLens(roleLens.toUpperCase());
        }
        return sessionRepository.save(session);
    }

    public SandboxSessionState getSessionState(String sessionId) {
        SandboxSession session = requireSession(sessionId);
        List<AssetService.AssetDto> assets = assetService.listAssets(WorkspaceScope.SANDBOX, sessionId, true);
        List<UtilityPermitService.PermitDto> permits = permitService.listPermits(WorkspaceScope.SANDBOX, sessionId);
        return new SandboxSessionState(session, assets, permits);
    }

    @Transactional
    public void deleteSession(String sessionId) {
        requireSession(sessionId);
        confirmationRepository.deleteBySandboxSessionId(sessionId);
        ticketRepository.deleteBySandboxSessionId(sessionId);
        releaseRepository.deleteBySandboxSessionId(sessionId);
        bgRepository.deleteBySandboxSessionId(sessionId);
        raBillRepository.deleteBySandboxSessionId(sessionId);
        permitRepository.deleteBySandboxSessionId(sessionId);
        assetRepository.deleteBySandboxSessionId(sessionId);
        dscRepository.deleteBySandboxSessionId(sessionId);
        alertLogRepository.deleteBySandboxSessionId(sessionId);
        auditEventRepository.deleteBySandboxSessionId(sessionId);
        sessionRepository.deleteById(sessionId);
        storageService.deleteSandboxPrefix(sessionId);
    }

    public record SandboxSessionState(SandboxSession session,
                                      List<AssetService.AssetDto> assets,
                                      List<UtilityPermitService.PermitDto> permits) {}
}
