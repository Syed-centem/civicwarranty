package org.civicwarranty.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.civicwarranty.domain.DefectAttribution;
import org.civicwarranty.domain.User;
import org.civicwarranty.domain.WorkspaceScope;
import org.civicwarranty.service.DefectService;
import org.civicwarranty.service.PdfNoticeService;
import org.civicwarranty.service.UtilityPermitService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
public class DefectController {

    private final DefectService defectService;
    private final UtilityPermitService permitService;
    private final PdfNoticeService pdfNoticeService;

    public DefectController(DefectService defectService,
                            UtilityPermitService permitService,
                            PdfNoticeService pdfNoticeService) {
        this.defectService = defectService;
        this.permitService = permitService;
        this.pdfNoticeService = pdfNoticeService;
    }

    @GetMapping("/api/permits")
    @PreAuthorize("hasAnyRole('ENGINEER','AUDITOR','CONTRACTOR')")
    public List<UtilityPermitService.PermitDto> listPermits() {
        return permitService.listPermits(WorkspaceScope.PRODUCTION, null);
    }

    @PostMapping("/api/permits")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ENGINEER','AUDITOR')")
    public UtilityPermitService.PermitDto createPermit(@Valid @RequestBody CreatePermitRequest req,
                                                       @AuthenticationPrincipal User actor) {
        return permitService.createPermit(
                WorkspaceScope.PRODUCTION, null,
                req.permitNumber(), req.agencyName(), req.utilityType(),
                req.geometryGeoJsonOrWkt(), req.validFrom(), req.validTo(),
                actor.getEmail(), actor.getRole().getName().name());
    }

    @GetMapping("/api/tickets")
    @PreAuthorize("hasAnyRole('ENGINEER','AUDITOR','CONTRACTOR')")
    public List<DefectService.TicketDto> listTickets() {
        return defectService.listTickets(WorkspaceScope.PRODUCTION, null, true);
    }

    @PostMapping("/api/tickets/{ticketId}/check-utility-overlap")
    @PreAuthorize("hasAnyRole('ENGINEER','AUDITOR')")
    public DefectService.TicketDto checkUtilityOverlap(@PathVariable Long ticketId,
                                                       @AuthenticationPrincipal User actor) {
        return defectService.checkUtilityOverlap(
                WorkspaceScope.PRODUCTION, null, ticketId,
                actor.getEmail(), actor.getRole().getName().name());
    }

    @PostMapping("/api/tickets/{ticketId}/override-attribution")
    @PreAuthorize("hasRole('ENGINEER')")
    public DefectService.TicketDto overrideAttribution(@PathVariable Long ticketId,
                                                       @Valid @RequestBody OverrideAttributionRequest req,
                                                       @AuthenticationPrincipal User actor) {
        return defectService.overrideAttribution(
                WorkspaceScope.PRODUCTION, null, ticketId,
                req.attribution(), req.permitId(), req.reasonCode(), req.notes(), actor);
    }

    @PostMapping("/api/tickets/{ticketId}/freeze")
    @PreAuthorize("hasAnyRole('ENGINEER','AUDITOR')")
    public DefectService.TicketDto freeze(@PathVariable Long ticketId, @AuthenticationPrincipal User actor) {
        return defectService.freezeRetention(
                WorkspaceScope.PRODUCTION, null, ticketId,
                actor.getEmail(), actor.getRole().getName().name());
    }

    @PostMapping("/api/tickets/{ticketId}/notice")
    @PreAuthorize("hasAnyRole('ENGINEER','AUDITOR')")
    public DefectService.TicketDto issueNotice(@PathVariable Long ticketId,
                                               @RequestBody(required = false) IssueNoticeRequest req,
                                               @AuthenticationPrincipal User actor) {
        int days = req != null && req.noticeWindowDays() != null ? req.noticeWindowDays() : 14;
        return defectService.issueNotice(
                WorkspaceScope.PRODUCTION, null, ticketId, days,
                actor.getEmail(), actor.getRole().getName().name());
    }

    @PostMapping("/api/tickets/{ticketId}/joint-inspection")
    @PreAuthorize("hasAnyRole('ENGINEER','AUDITOR')")
    public DefectService.TicketDto jointInspection(@PathVariable Long ticketId,
                                                   @Valid @RequestBody JointInspectionRequest req,
                                                   @AuthenticationPrincipal User actor) {
        return defectService.logJointInspection(
                WorkspaceScope.PRODUCTION, null, ticketId, req.notes(),
                actor.getEmail(), actor.getRole().getName().name());
    }

    @PostMapping(value = "/api/tickets/{ticketId}/repair", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('CONTRACTOR','ENGINEER')")
    public DefectService.TicketDto submitRepair(@PathVariable Long ticketId,
                                                @RequestParam double repairLat,
                                                @RequestParam double repairLng,
                                                @RequestParam(required = false) String clientSha256,
                                                @RequestPart("photo") MultipartFile photo,
                                                @AuthenticationPrincipal User actor) {
        return defectService.submitRepair(
                WorkspaceScope.PRODUCTION, null, ticketId,
                repairLat, repairLng, clientSha256, photo,
                actor.getEmail(), actor.getRole().getName().name());
    }

    @PostMapping("/api/tickets/{ticketId}/verify")
    @PreAuthorize("hasAnyRole('ENGINEER','AUDITOR')")
    public DefectService.TicketDto verifyRepair(@PathVariable Long ticketId, @AuthenticationPrincipal User actor) {
        return defectService.verifyRepairAndSignOff(
                WorkspaceScope.PRODUCTION, null, ticketId,
                actor.getId(), actor.getEmail(), actor.getRole().getName().name());
    }

    @PostMapping("/api/tickets/{ticketId}/escalate")
    @PreAuthorize("hasAnyRole('ENGINEER','AUDITOR')")
    public DefectService.TicketDto escalate(@PathVariable Long ticketId,
                                            @Valid @RequestBody EscalateRequest req,
                                            @AuthenticationPrincipal User actor) {
        return defectService.escalatePenalty(
                WorkspaceScope.PRODUCTION, null, ticketId,
                req.thirdPartyEstimateInr(), req.overheadPenaltyPct(), req.forceTimeout(),
                actor.getEmail(), actor.getRole().getName().name());
    }

    @GetMapping("/api/tickets/{ticketId}/notice.pdf")
    @PreAuthorize("hasAnyRole('ENGINEER','AUDITOR','CONTRACTOR')")
    public ResponseEntity<byte[]> downloadNoticePdf(@PathVariable Long ticketId) {
        byte[] pdf = pdfNoticeService.generateDefectNoticePdf(WorkspaceScope.PRODUCTION, null, ticketId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=dlp-notice-" + ticketId + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    public record CreatePermitRequest(
            @NotBlank String permitNumber,
            @NotBlank String agencyName,
            @NotBlank String utilityType,
            @NotBlank String geometryGeoJsonOrWkt,
            @NotNull LocalDate validFrom,
            @NotNull LocalDate validTo
    ) {}

    public record OverrideAttributionRequest(
            @NotNull DefectAttribution attribution,
            Long permitId,
            @NotBlank String reasonCode,
            String notes
    ) {}

    public record IssueNoticeRequest(Integer noticeWindowDays) {}
    public record JointInspectionRequest(@NotBlank String notes) {}
    public record EscalateRequest(
            @NotNull BigDecimal thirdPartyEstimateInr,
            BigDecimal overheadPenaltyPct,
            boolean forceTimeout
    ) {}
}
