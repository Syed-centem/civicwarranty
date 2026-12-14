package org.civicwarranty.service;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.civicwarranty.controller.ApiException;
import org.civicwarranty.domain.*;
import org.civicwarranty.repository.AssetRepository;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Point;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

@Service
public class AssetService {

    private final AssetRepository assetRepository;
    private final ContractRuleService contractRuleService;
    private final GeometryUtils geometryUtils;
    private final StorageService storageService;
    private final AuditChainService auditChainService;

    public AssetService(AssetRepository assetRepository,
                        ContractRuleService contractRuleService,
                        GeometryUtils geometryUtils,
                        StorageService storageService,
                        AuditChainService auditChainService) {
        this.assetRepository = assetRepository;
        this.contractRuleService = contractRuleService;
        this.geometryUtils = geometryUtils;
        this.storageService = storageService;
        this.auditChainService = auditChainService;
    }

    @Transactional
    public Asset createAsset(WorkspaceScope scope,
                             String sessionId,
                             CreateAssetCommand cmd,
                             MultipartFile completionCert,
                             String actorEmail,
                             String actorRole) {
        if (assetRepository.findByAssetCodeInScope(cmd.assetCode(), scope, sessionId).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Asset code already exists in scope: " + cmd.assetCode());
        }
        Geometry geom = geometryUtils.parseGeometry(cmd.geometryGeoJsonOrWkt());
        Point centroid = geometryUtils.computeCentroid(geom);
        LocalDate dlpExpiry = contractRuleService.computeDlpExpiry(
                cmd.contractTemplateCode(), cmd.assetType(), cmd.sanctionedCostInr(),
                cmd.certifiedCompletionDate(), cmd.customDnpMonths(), cmd.structuralWork());

        BigDecimal rate = cmd.retentionRatePct() != null ? cmd.retentionRatePct() : new BigDecimal("5.00");
        BigDecimal initialLocked = cmd.initialLockedRetentionInr() != null
                ? cmd.initialLockedRetentionInr()
                : cmd.sanctionedCostInr().multiply(rate).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);

        Asset asset = new Asset();
        asset.assignScope(scope, sessionId);
        asset.setAssetCode(cmd.assetCode().trim());
        asset.setName(cmd.name().trim());
        asset.setAssetType(cmd.assetType());
        asset.setDepartmentCode(cmd.departmentCode().trim());
        asset.setWardCode(cmd.wardCode().trim());
        asset.setZoneCode(cmd.zoneCode().trim());
        asset.setContractorName(cmd.contractorName().trim());
        asset.setContractorRegNo(cmd.contractorRegNo().trim());
        asset.setContractorEmail(cmd.contractorEmail().trim());
        asset.setContractTemplateCode(cmd.contractTemplateCode().trim());
        asset.setSanctionedCostInr(cmd.sanctionedCostInr());
        asset.setLengthKm(cmd.lengthKm() != null ? cmd.lengthKm() : BigDecimal.ZERO);
        asset.setGeometry(geom);
        asset.setCentroid(centroid);
        asset.setCertifiedCompletionDate(cmd.certifiedCompletionDate());
        asset.setWorkmanshipDlpExpiry(dlpExpiry);
        asset.setPhasedHandoverDatesJson(cmd.phasedHandoverDatesJson());
        asset.setSpecialistBondsJson(cmd.specialistBondsJson());
        asset.setRetentionRatePct(rate);
        asset.setLockedRetentionInr(initialLocked);
        asset.setRetentionStatus("LOCKED");

        if (completionCert != null && !completionCert.isEmpty()) {
            StorageService.StoredObject stored = storageService.uploadEvidence(
                    scope, sessionId, "completion-certs", completionCert, null);
            asset.setCompletionCertObjectKey(stored.objectKey());
            asset.setCompletionCertSha256(stored.sha256());
        }

        Asset saved = assetRepository.save(asset);
        auditChainService.appendEvent(scope, sessionId, "ASSET", String.valueOf(saved.getId()),
                "ASSET_REGISTERED", actorEmail, actorRole,
                Map.of("assetCode", saved.getAssetCode(), "template", saved.getContractTemplateCode(),
                        "dlpExpiry", saved.getWorkmanshipDlpExpiry().toString()));
        return saved;
    }

    public List<AssetDto> listAssets(WorkspaceScope scope, String sessionId, boolean includeContact) {
        return assetRepository.findAllInScope(scope, sessionId).stream()
                .map(a -> toDto(a, includeContact))
                .toList();
    }

    public AssetDto getPublicAssetCard(String assetCode) {
        Asset asset = assetRepository.findByAssetCodeInScope(assetCode, WorkspaceScope.PRODUCTION, null)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Production asset not found: " + assetCode));
        return toDto(asset, false);
    }

    public List<AssetDto> lookupByGps(WorkspaceScope scope, String sessionId, double lat, double lng, double radiusMeters) {
        String wkt = geometryUtils.toPointWkt(lat, lng);
        return assetRepository.findNearbyInScope(scope.name(), sessionId, wkt, radiusMeters).stream()
                .map(a -> toDto(a, false))
                .toList();
    }

    public AssetDto toDto(Asset a, boolean includeContact) {
        long remainingDays = ChronoUnit.DAYS.between(LocalDate.now(), a.getWorkmanshipDlpExpiry());
        GovernanceMode govMode = contractRuleService.getGovernanceMode(a.getDepartmentCode());
        return new AssetDto(
                a.getId(),
                a.getAssetCode(),
                a.getName(),
                a.getAssetType().name(),
                a.getDepartmentCode(),
                govMode.name(),
                a.getWardCode(),
                a.getZoneCode(),
                a.getContractorName(),
                a.getContractorRegNo(),
                includeContact ? a.getContractorEmail() : null,
                a.getContractTemplateCode(),
                a.getSanctionedCostInr(),
                a.getLengthKm(),
                geometryUtils.toGeoJson(a.getGeometry()),
                geometryUtils.extractLat(a.getCentroid()),
                geometryUtils.extractLng(a.getCentroid()),
                a.getCompletionCertObjectKey(),
                a.getCompletionCertSha256(),
                a.getPhasedHandoverDatesJson(),
                a.getCertifiedCompletionDate(),
                a.getWorkmanshipDlpExpiry(),
                remainingDays,
                a.getSpecialistBondsJson(),
                a.getRetentionRatePct(),
                a.getLockedRetentionInr(),
                a.getTranche1ReleasedInr(),
                a.getTranche2ReleasedInr(),
                a.getRetentionStatus(),
                a.getWorkspaceScope().name()
        );
    }

    public record CreateAssetCommand(
            String assetCode,
            String name,
            AssetType assetType,
            String departmentCode,
            String wardCode,
            String zoneCode,
            String contractorName,
            String contractorRegNo,
            String contractorEmail,
            String contractTemplateCode,
            BigDecimal sanctionedCostInr,
            BigDecimal lengthKm,
            String geometryGeoJsonOrWkt,
            LocalDate certifiedCompletionDate,
            Integer customDnpMonths,
            boolean structuralWork,
            String phasedHandoverDatesJson,
            String specialistBondsJson,
            BigDecimal retentionRatePct,
            BigDecimal initialLockedRetentionInr
    ) {}

    public record AssetDto(
            Long id,
            String assetCode,
            String name,
            String assetType,
            String departmentCode,
            String governanceMode,
            String wardCode,
            String zoneCode,
            String contractorName,
            String contractorRegNo,
            String contractorEmail,
            String contractTemplateCode,
            BigDecimal sanctionedCostInr,
            BigDecimal lengthKm,
            ObjectNode geometry,
            double centroidLat,
            double centroidLng,
            String completionCertObjectKey,
            String completionCertSha256,
            String phasedHandoverDatesJson,
            LocalDate certifiedCompletionDate,
            LocalDate workmanshipDlpExpiry,
            long remainingDlpDays,
            String specialistBondsJson,
            BigDecimal retentionRatePct,
            BigDecimal lockedRetentionInr,
            BigDecimal tranche1ReleasedInr,
            BigDecimal tranche2ReleasedInr,
            String retentionStatus,
            String workspaceScope
    ) {}
}
