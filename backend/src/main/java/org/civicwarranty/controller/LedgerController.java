package org.civicwarranty.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.civicwarranty.domain.BankGuarantee;
import org.civicwarranty.domain.RaBill;
import org.civicwarranty.domain.RetentionRelease;
import org.civicwarranty.domain.User;
import org.civicwarranty.domain.WorkspaceScope;
import org.civicwarranty.service.RetentionLedgerService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/ledger/assets/{assetId}")
public class LedgerController {

    private final RetentionLedgerService ledgerService;

    public LedgerController(RetentionLedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ENGINEER','AUDITOR','CONTRACTOR')")
    public RetentionLedgerService.LedgerSummary getLedger(@PathVariable Long assetId) {
        return ledgerService.getAssetLedger(WorkspaceScope.PRODUCTION, null, assetId);
    }

    @PostMapping("/ra-bills")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ENGINEER','AUDITOR')")
    public RaBill addRaBill(@PathVariable Long assetId,
                            @Valid @RequestBody RaBillRequest req,
                            @AuthenticationPrincipal User actor) {
        return ledgerService.recordRaBill(
                WorkspaceScope.PRODUCTION, null, assetId,
                req.billNumber(), req.billDate(), req.grossAmountInr(), req.retentionPct(),
                req.gstDeductedInr(), req.tdsDeductedInr(), req.trancheTarget(),
                actor.getEmail(), actor.getRole().getName().name());
    }

    @PostMapping("/bank-guarantees")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ENGINEER','AUDITOR')")
    public BankGuarantee addBankGuarantee(@PathVariable Long assetId,
                                          @Valid @RequestBody BankGuaranteeRequest req,
                                          @AuthenticationPrincipal User actor) {
        return ledgerService.registerBankGuarantee(
                WorkspaceScope.PRODUCTION, null, assetId,
                req.instrumentNumber(), req.issuingBank(), req.amountInr(),
                req.issueDate(), req.expiryDate(), req.trancheScope(),
                actor.getEmail(), actor.getRole().getName().name());
    }

    @PostMapping(value = "/releases", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('AUDITOR')")
    public RetentionRelease releaseTranche(@PathVariable Long assetId,
                                           @RequestPart("payload") @Valid ReleaseRequest req,
                                           @RequestPart(value = "finalCompletionCert", required = false) MultipartFile fcc,
                                           @AuthenticationPrincipal User actor) {
        return ledgerService.releaseTranche(
                WorkspaceScope.PRODUCTION, null, assetId,
                req.tranche(), req.amountInr(), req.gstReconciledInr(), req.tdsReconciledInr(),
                req.gstCertificateRef(), req.tdsCertificateRef(), fcc,
                actor.getId(), actor.getEmail(), actor.getRole().getName().name());
    }

    public record RaBillRequest(
            @NotBlank String billNumber,
            @NotNull LocalDate billDate,
            @NotNull BigDecimal grossAmountInr,
            @NotNull BigDecimal retentionPct,
            @NotNull BigDecimal gstDeductedInr,
            @NotNull BigDecimal tdsDeductedInr,
            String trancheTarget
    ) {}

    public record BankGuaranteeRequest(
            @NotBlank String instrumentNumber,
            @NotBlank String issuingBank,
            @NotNull BigDecimal amountInr,
            @NotNull LocalDate issueDate,
            @NotNull LocalDate expiryDate,
            String trancheScope
    ) {}

    public record ReleaseRequest(
            @NotBlank String tranche,
            @NotNull BigDecimal amountInr,
            @NotNull BigDecimal gstReconciledInr,
            @NotNull BigDecimal tdsReconciledInr,
            @NotBlank String gstCertificateRef,
            @NotBlank String tdsCertificateRef
    ) {}
}
