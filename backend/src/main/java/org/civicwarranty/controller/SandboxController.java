package org.civicwarranty.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.civicwarranty.domain.*;
import org.civicwarranty.service.*;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/sandbox")
public class SandboxController {

    private final SandboxTourService sandboxTourService;
    private final DefectService defectService;
    private final RetentionLedgerService ledgerService;
    private final PdfNoticeService pdfNoticeService;
    private final TenderOverlapService tenderOverlapService;
    private final AuditChainService auditChainService;

    public SandboxController(SandboxTourService sandboxTourService,
                             DefectService defectService,
                             RetentionLedgerService ledgerService,
                             PdfNoticeService pdfNoticeService,
                             TenderOverlapService tenderOverlapService,
                             AuditChainService auditChainService) {
        this.sandboxTourService = sandboxTourService;
        this.defectService = defectService;
        this.ledgerService = ledgerService;
        this.pdfNoticeService = pdfNoticeService;
        this.tenderOverlapService = tenderOverlapService;
        this.auditChainService = auditChainService;
    }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public SandboxTourService.SandboxSessionState createSession(@RequestBody(required = false) CreateSessionRequest req) {
        return sandboxTourService.createSession(req != null ? req.targetEmail() : null);
    }

    @GetMapping("/sessions/{sessionId}")
    public SandboxTourService.SandboxSessionState getSession(@PathVariable String sessionId) {
        return sandboxTourService.getSessionState(sessionId);
    }

    @PatchMapping("/sessions/{sessionId}/progress")
    public SandboxSession updateProgress(@PathVariable String sessionId,
                                         @RequestBody ProgressRequest req) {
        return sandboxTourService.updateProgress(sessionId, req.currentStep(), req.activeRoleLens());
    }

    @DeleteMapping("/sessions/{sessionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSession(@PathVariable String sessionId) {
        sandboxTourService.deleteSession(sessionId);
    }

    @GetMapping("/sessions/{sessionId}/tickets")
    public List<DefectService.TicketDto> listTickets(@PathVariable String sessionId) {
        sandboxTourService.requireSession(sessionId);
        return defectService.listTickets(WorkspaceScope.SANDBOX, sessionId, true);
    }

    @PostMapping(value = "/sessions/{sessionId}/defects", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public DefectService.IntakeResult submitDefect(
            @PathVariable String sessionId,
            @RequestParam(required = false) String assetCode,
            @RequestParam double lat,
            @RequestParam double lng,
            @RequestParam(required = false) Double accuracyMeters,
            @RequestParam String title,
            @RequestParam String description,
            @RequestParam(defaultValue = "en") String languageCode,
            @RequestParam(required = false) String reporterName,
            @RequestParam(required = false) String clientSha256,
            @RequestPart(value = "photo", required = false) MultipartFile photo) {
        sandboxTourService.requireSession(sessionId);
        return defectService.submitDefect(
                WorkspaceScope.SANDBOX, sessionId, assetCode,
                lat, lng, accuracyMeters, title, description,
                languageCode, reporterName, null, clientSha256, photo);
    }

    @PostMapping("/sessions/{sessionId}/tickets/{ticketId}/check-utility-overlap")
    public DefectService.TicketDto checkUtilityOverlap(@PathVariable String sessionId, @PathVariable Long ticketId) {
        sandboxTourService.requireSession(sessionId);
        return defectService.checkUtilityOverlap(WorkspaceScope.SANDBOX, sessionId, ticketId,
                "sandbox-engineer", "ENGINEER");
    }

    @PostMapping("/sessions/{sessionId}/tickets/{ticketId}/override-attribution")
    public DefectService.TicketDto overrideAttribution(@PathVariable String sessionId,
                                                       @PathVariable Long ticketId,
                                                       @Valid @RequestBody DefectController.OverrideAttributionRequest req) {
        sandboxTourService.requireSession(sessionId);
        return defectService.overrideAttribution(
                WorkspaceScope.SANDBOX, sessionId, ticketId,
                req.attribution(), req.permitId(), req.reasonCode(), req.notes(), null);
    }

    @PostMapping("/sessions/{sessionId}/tickets/{ticketId}/freeze")
    public DefectService.TicketDto freeze(@PathVariable String sessionId, @PathVariable Long ticketId) {
        sandboxTourService.requireSession(sessionId);
        return defectService.freezeRetention(WorkspaceScope.SANDBOX, sessionId, ticketId,
                "sandbox-engineer", "ENGINEER");
    }

    @PostMapping("/sessions/{sessionId}/tickets/{ticketId}/notice")
    public DefectService.TicketDto issueNotice(@PathVariable String sessionId,
                                               @PathVariable Long ticketId,
                                               @RequestBody(required = false) DefectController.IssueNoticeRequest req) {
        sandboxTourService.requireSession(sessionId);
        int days = req != null && req.noticeWindowDays() != null ? req.noticeWindowDays() : 14;
        return defectService.issueNotice(WorkspaceScope.SANDBOX, sessionId, ticketId, days,
                "sandbox-engineer", "ENGINEER");
    }

    @GetMapping("/sessions/{sessionId}/tickets/{ticketId}/notice.pdf")
    public ResponseEntity<byte[]> downloadNoticePdf(@PathVariable String sessionId, @PathVariable Long ticketId) {
        sandboxTourService.requireSession(sessionId);
        byte[] pdf = pdfNoticeService.generateDefectNoticePdf(WorkspaceScope.SANDBOX, sessionId, ticketId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=sandbox-dlp-notice-" + ticketId + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @PostMapping("/sessions/{sessionId}/tickets/{ticketId}/joint-inspection")
    public DefectService.TicketDto jointInspection(@PathVariable String sessionId,
                                                   @PathVariable Long ticketId,
                                                   @RequestBody(required = false) Map<String, String> body) {
        sandboxTourService.requireSession(sessionId);
        String notes = body != null && body.get("notes") != null ? body.get("notes") : "Sandbox joint inspection logged";
        return defectService.logJointInspection(WorkspaceScope.SANDBOX, sessionId, ticketId, notes,
                "sandbox-engineer", "ENGINEER");
    }

    @PostMapping(value = "/sessions/{sessionId}/tickets/{ticketId}/repair", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DefectService.TicketDto submitRepair(@PathVariable String sessionId,
                                                @PathVariable Long ticketId,
                                                @RequestParam double repairLat,
                                                @RequestParam double repairLng,
                                                @RequestParam(required = false) String clientSha256,
                                                @RequestPart("photo") MultipartFile photo) {
        sandboxTourService.requireSession(sessionId);
        return defectService.submitRepair(
                WorkspaceScope.SANDBOX, sessionId, ticketId,
                repairLat, repairLng, clientSha256, photo,
                "sandbox-contractor", "CONTRACTOR");
    }

    @PostMapping("/sessions/{sessionId}/tickets/{ticketId}/verify")
    public DefectService.TicketDto verifyRepair(@PathVariable String sessionId, @PathVariable Long ticketId) {
        sandboxTourService.requireSession(sessionId);
        return defectService.verifyRepairAndSignOff(
                WorkspaceScope.SANDBOX, sessionId, ticketId, null,
                "sandbox-auditor", "AUDITOR");
    }

    @GetMapping("/sessions/{sessionId}/ledger/{assetId}")
    public RetentionLedgerService.LedgerSummary getLedger(@PathVariable String sessionId, @PathVariable Long assetId) {
        sandboxTourService.requireSession(sessionId);
        return ledgerService.getAssetLedger(WorkspaceScope.SANDBOX, sessionId, assetId);
    }

    @PostMapping(value = "/sessions/{sessionId}/ledger/{assetId}/release-tranche2", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public RetentionRelease releaseTranche2(@PathVariable String sessionId,
                                            @PathVariable Long assetId,
                                            @RequestPart("payload") @Valid SandboxReleaseRequest req,
                                            @RequestPart(value = "finalCompletionCert", required = false) MultipartFile fcc) {
        sandboxTourService.requireSession(sessionId);
        return ledgerService.releaseTranche(
                WorkspaceScope.SANDBOX, sessionId, assetId,
                "TRANCHE_2", req.amountInr(), req.gstReconciledInr(), req.tdsReconciledInr(),
                req.gstCertificateRef(), req.tdsCertificateRef(), fcc,
                null, "sandbox-auditor", "AUDITOR");
    }

    @PostMapping("/sessions/{sessionId}/tenders/check-overlap")
    public TenderOverlapService.TenderOverlapResponse checkTenderOverlap(@PathVariable String sessionId,
                                                                         @Valid @RequestBody TenderExportAuditController.TenderOverlapRequest req) {
        sandboxTourService.requireSession(sessionId);
        return tenderOverlapService.checkOverlap(WorkspaceScope.SANDBOX, sessionId, req.proposedGeometryGeoJsonOrWkt());
    }

    @GetMapping("/sessions/{sessionId}/audit/events")
    public List<AuditEvent> listAuditEvents(@PathVariable String sessionId) {
        sandboxTourService.requireSession(sessionId);
        return auditChainService.listChain(WorkspaceScope.SANDBOX, sessionId);
    }

    @GetMapping("/sessions/{sessionId}/audit/verify")
    public AuditChainService.VerificationResult verifyAudit(@PathVariable String sessionId) {
        sandboxTourService.requireSession(sessionId);
        return auditChainService.verifyChain(WorkspaceScope.SANDBOX, sessionId);
    }

    public record CreateSessionRequest(String targetEmail) {}
    public record ProgressRequest(int currentStep, String activeRoleLens) {}
    public record SandboxReleaseRequest(
            @NotNull BigDecimal amountInr,
            @NotNull BigDecimal gstReconciledInr,
            @NotNull BigDecimal tdsReconciledInr,
            @NotBlank String gstCertificateRef,
            @NotBlank String tdsCertificateRef
    ) {}
}
