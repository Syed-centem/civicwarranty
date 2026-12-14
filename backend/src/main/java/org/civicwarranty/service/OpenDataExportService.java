package org.civicwarranty.service;

import org.civicwarranty.domain.Asset;
import org.civicwarranty.domain.DefectTicket;
import org.civicwarranty.domain.WorkspaceScope;
import org.civicwarranty.repository.AssetRepository;
import org.civicwarranty.repository.DefectTicketRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class OpenDataExportService {

    private final AssetRepository assetRepository;
    private final DefectTicketRepository defectTicketRepository;
    private final GeometryUtils geometryUtils;

    public OpenDataExportService(AssetRepository assetRepository,
                                 DefectTicketRepository defectTicketRepository,
                                 GeometryUtils geometryUtils) {
        this.assetRepository = assetRepository;
        this.defectTicketRepository = defectTicketRepository;
        this.geometryUtils = geometryUtils;
    }

    public Map<String, Object> exportOcdsV115() {
        List<Asset> prodAssets = assetRepository.findAllInScope(WorkspaceScope.PRODUCTION, null);
        List<Map<String, Object>> releases = prodAssets.stream().map(a -> {
            List<DefectTicket> tickets = defectTicketRepository.findByAssetInScope(a.getId(), WorkspaceScope.PRODUCTION, null);
            Map<String, Object> rel = new LinkedHashMap<>();
            rel.put("ocid", "ocds-civicwarranty-" + a.getAssetCode());
            rel.put("id", a.getAssetCode() + "-dlp-release");
            rel.put("date", Instant.now().toString());
            rel.put("tag", List.of("implementation", "contract"));
            rel.put("initiationType", "tender");
            rel.put("parties", List.of(
                    Map.of("id", a.getDepartmentCode(), "name", a.getDepartmentCode(), "roles", List.of("procuringEntity")),
                    Map.of("id", a.getContractorRegNo(), "name", a.getContractorName(), "roles", List.of("supplier"))
            ));
            rel.put("contracts", List.of(Map.of(
                    "id", a.getAssetCode(),
                    "title", a.getName(),
                    "status", a.getRetentionStatus(),
                    "value", Map.of("amount", a.getSanctionedCostInr(), "currency", "INR"),
                    "period", Map.of(
                            "startDate", a.getCertifiedCompletionDate().toString(),
                            "endDate", a.getWorkmanshipDlpExpiry().toString()
                    ),
                    "implementation", Map.of(
                            "lockedRetentionInr", a.getLockedRetentionInr(),
                            "defectTicketCount", tickets.size()
                    )
            )));
            return rel;
        }).toList();

        Map<String, Object> pkg = new LinkedHashMap<>();
        pkg.put("version", "1.1");
        pkg.put("specificationVersion", "1.1.5");
        pkg.put("uri", "https://civicwarranty.gov.in/api/exports/ocds");
        pkg.put("publishedDate", Instant.now().toString());
        pkg.put("publisher", Map.of("name", "CivicWarranty Municipal Public Works Registry"));
        pkg.put("license", "https://opendatacommons.org/licenses/pddl/1.0/");
        pkg.put("releases", releases);
        return pkg;
    }

    public Map<String, Object> exportOc4idsV095() {
        List<Asset> prodAssets = assetRepository.findAllInScope(WorkspaceScope.PRODUCTION, null);
        List<Map<String, Object>> projects = prodAssets.stream().map(a -> {
            Map<String, Object> proj = new LinkedHashMap<>();
            proj.put("id", "oc4ids-civicwarranty-" + a.getAssetCode());
            proj.put("title", a.getName());
            proj.put("type", a.getAssetType().name().toLowerCase());
            proj.put("sector", List.of(a.getDepartmentCode()));
            proj.put("status", a.getRetentionStatus());
            proj.put("budget", Map.of("amount", Map.of("amount", a.getSanctionedCostInr(), "currency", "INR")));
            proj.put("locations", List.of(Map.of(
                    "id", a.getWardCode(),
                    "description", "Zone " + a.getZoneCode() + ", Ward " + a.getWardCode(),
                    "geometry", geometryUtils.toGeoJson(a.getGeometry())
            )));
            proj.put("period", Map.of(
                    "startDate", a.getCertifiedCompletionDate().toString(),
                    "endDate", a.getWorkmanshipDlpExpiry().toString()
            ));
            proj.put("contractingProcesses", List.of(Map.of(
                    "id", a.getAssetCode(),
                    "summary", Map.of(
                            "title", a.getName(),
                            "contractTemplate", a.getContractTemplateCode(),
                            "suppliers", List.of(Map.of("id", a.getContractorRegNo(), "name", a.getContractorName())),
                            "lockedRetentionInr", a.getLockedRetentionInr()
                    )
            )));
            return proj;
        }).toList();

        Map<String, Object> pkg = new LinkedHashMap<>();
        pkg.put("version", "0.9.5");
        pkg.put("uri", "https://civicwarranty.gov.in/api/exports/oc4ids");
        pkg.put("publishedDate", Instant.now().toString());
        pkg.put("publisher", Map.of("name", "CivicWarranty Open Infrastructure Contracting Registry"));
        pkg.put("projects", projects);
        return pkg;
    }
}
