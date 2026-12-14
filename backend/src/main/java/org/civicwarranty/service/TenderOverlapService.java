package org.civicwarranty.service;

import org.civicwarranty.domain.Asset;
import org.civicwarranty.domain.WorkspaceScope;
import org.civicwarranty.repository.AssetRepository;
import org.locationtech.jts.geom.Geometry;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class TenderOverlapService {

    private final AssetRepository assetRepository;
    private final GeometryUtils geometryUtils;

    public TenderOverlapService(AssetRepository assetRepository, GeometryUtils geometryUtils) {
        this.assetRepository = assetRepository;
        this.geometryUtils = geometryUtils;
    }

    public TenderOverlapResponse checkOverlap(WorkspaceScope scope, String sessionId, String proposedGeometryGeoJsonOrWkt) {
        Geometry geom = geometryUtils.parseGeometry(proposedGeometryGeoJsonOrWkt);
        String wkt = geometryUtils.toWkt(geom);
        LocalDate today = LocalDate.now();
        List<Asset> conflicts = assetRepository.findIntersectingActiveDlpAssets(scope.name(), sessionId, wkt, today);
        List<OverlapConflict> items = conflicts.stream()
                .map(a -> new OverlapConflict(
                        a.getAssetCode(),
                        a.getName(),
                        a.getContractorName(),
                        a.getWorkmanshipDlpExpiry(),
                        ChronoUnit.DAYS.between(today, a.getWorkmanshipDlpExpiry()),
                        a.getLockedRetentionInr(),
                        a.getRetentionStatus()
                ))
                .toList();
        return new TenderOverlapResponse(!items.isEmpty(), items.size(), items);
    }

    public record OverlapConflict(String assetCode, String assetName, String contractorName,
                                  LocalDate dlpExpiry, long remainingDlpDays,
                                  BigDecimal lockedRetentionInr, String retentionStatus) {}

    public record TenderOverlapResponse(boolean blockedByActiveDlp, int conflictCount, List<OverlapConflict> conflicts) {}
}
