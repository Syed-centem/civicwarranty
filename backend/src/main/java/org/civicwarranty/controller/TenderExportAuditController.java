package org.civicwarranty.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.civicwarranty.domain.AuditEvent;
import org.civicwarranty.domain.WorkspaceScope;
import org.civicwarranty.service.AuditChainService;
import org.civicwarranty.service.OpenDataExportService;
import org.civicwarranty.service.TenderOverlapService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class TenderExportAuditController {

    private final TenderOverlapService tenderOverlapService;
    private final OpenDataExportService openDataExportService;
    private final AuditChainService auditChainService;

    public TenderExportAuditController(TenderOverlapService tenderOverlapService,
                                       OpenDataExportService openDataExportService,
                                       AuditChainService auditChainService) {
        this.tenderOverlapService = tenderOverlapService;
        this.openDataExportService = openDataExportService;
        this.auditChainService = auditChainService;
    }

    @PostMapping("/api/tenders/check-overlap")
    @PreAuthorize("hasAnyRole('ENGINEER','AUDITOR')")
    public TenderOverlapService.TenderOverlapResponse checkTenderOverlap(@Valid @RequestBody TenderOverlapRequest req) {
        return tenderOverlapService.checkOverlap(WorkspaceScope.PRODUCTION, null, req.proposedGeometryGeoJsonOrWkt());
    }

    @GetMapping("/api/exports/ocds")
    public Map<String, Object> exportOcds() {
        return openDataExportService.exportOcdsV115();
    }

    @GetMapping("/api/exports/oc4ids")
    public Map<String, Object> exportOc4ids() {
        return openDataExportService.exportOc4idsV095();
    }

    @GetMapping("/api/audit/events")
    @PreAuthorize("hasAnyRole('ENGINEER','AUDITOR')")
    public List<AuditEvent> listProductionAuditEvents() {
        return auditChainService.listChain(WorkspaceScope.PRODUCTION, null);
    }

    @GetMapping("/api/audit/verify")
    public AuditChainService.VerificationResult verifyProductionAuditChain() {
        return auditChainService.verifyChain(WorkspaceScope.PRODUCTION, null);
    }

    public record TenderOverlapRequest(@NotBlank String proposedGeometryGeoJsonOrWkt) {}
}
