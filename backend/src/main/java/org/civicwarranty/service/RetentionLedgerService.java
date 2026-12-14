package org.civicwarranty.service;

import org.civicwarranty.controller.ApiException;
import org.civicwarranty.domain.*;
import org.civicwarranty.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
public class RetentionLedgerService {

    private final AssetRepository assetRepository;
    private final RaBillRepository raBillRepository;
    private final BankGuaranteeRepository bankGuaranteeRepository;
    private final RetentionReleaseRepository retentionReleaseRepository;
    private final DefectTicketRepository defectTicketRepository;
    private final ContractRuleService contractRuleService;
    private final DscSigningService dscSigningService;
    private final StorageService storageService;
    private final AuditChainService auditChainService;

    public RetentionLedgerService(AssetRepository assetRepository,
                                  RaBillRepository raBillRepository,
                                  BankGuaranteeRepository bankGuaranteeRepository,
                                  RetentionReleaseRepository retentionReleaseRepository,
                                  DefectTicketRepository defectTicketRepository,
                                  ContractRuleService contractRuleService,
                                  DscSigningService dscSigningService,
                                  StorageService storageService,
                                  AuditChainService auditChainService) {
        this.assetRepository = assetRepository;
        this.raBillRepository = raBillRepository;
        this.bankGuaranteeRepository = bankGuaranteeRepository;
        this.retentionReleaseRepository = retentionReleaseRepository;
        this.defectTicketRepository = defectTicketRepository;
        this.contractRuleService = contractRuleService;
        this.dscSigningService = dscSigningService;
        this.storageService = storageService;
        this.auditChainService = auditChainService;
    }

    @Transactional
    public RaBill recordRaBill(WorkspaceScope scope,
                               String sessionId,
                               Long assetId,
                               String billNumber,
                               LocalDate billDate,
                               BigDecimal grossAmountInr,
                               BigDecimal retentionPct,
                               BigDecimal gstDeductedInr,
                               BigDecimal tdsDeductedInr,
                               String trancheTarget,
                               String actorEmail,
                               String actorRole) {
        if (retentionPct.compareTo(new BigDecimal("5.00")) < 0 || retentionPct.compareTo(new BigDecimal("10.00")) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Retention percentage must be between 5% and 10%");
        }
        Asset asset = assetRepository.findByIdInScope(assetId, scope, sessionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Asset not found in scope"));

        BigDecimal retentionDeducted = grossAmountInr.multiply(retentionPct)
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        BigDecimal netPayable = grossAmountInr
                .subtract(retentionDeducted)
                .subtract(gstDeductedInr)
                .subtract(tdsDeductedInr);

        RaBill bill = new RaBill();
        bill.assignScope(scope, sessionId);
        bill.setAssetId(asset.getId());
        bill.setBillNumber(billNumber);
        bill.setBillDate(billDate);
        bill.setGrossAmountInr(grossAmountInr);
        bill.setRetentionPct(retentionPct);
        bill.setRetentionDeductedInr(retentionDeducted);
        bill.setGstDeductedInr(gstDeductedInr);
        bill.setTdsDeductedInr(tdsDeductedInr);
        bill.setNetPayableInr(netPayable);
        bill.setTrancheTarget(trancheTarget != null ? trancheTarget : "TRANCHE_1");
        RaBill saved = raBillRepository.save(bill);

        asset.setLockedRetentionInr(asset.getLockedRetentionInr().add(retentionDeducted));
        assetRepository.save(asset);

        auditChainService.appendEvent(scope, sessionId, "RA_BILL", String.valueOf(saved.getId()),
                "RA_BILL_RECORDED", actorEmail, actorRole,
                Map.of("assetCode", asset.getAssetCode(), "billNumber", billNumber,
                        "retentionDeductedInr", retentionDeducted, "gst", gstDeductedInr, "tds", tdsDeductedInr));
        return saved;
    }

    @Transactional
    public BankGuarantee registerBankGuarantee(WorkspaceScope scope,
                                               String sessionId,
                                               Long assetId,
                                               String instrumentNumber,
                                               String issuingBank,
                                               BigDecimal amountInr,
                                               LocalDate issueDate,
                                               LocalDate expiryDate,
                                               String trancheScope,
                                               String actorEmail,
                                               String actorRole) {
        Asset asset = assetRepository.findByIdInScope(assetId, scope, sessionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Asset not found in scope"));
        ContractTemplate tpl = contractRuleService.getTemplate(asset.getContractTemplateCode());
        LocalDate minExpiry = asset.getWorkmanshipDlpExpiry().plusDays(tpl.getPerformanceSecurityBufferDays());
        if (expiryDate.isBefore(minExpiry) && "PMGSY_5YR".equals(tpl.getCode())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "PMGSY_5YR requires Bank Guarantee valid at least " + tpl.getPerformanceSecurityBufferDays()
                            + " days past DLP expiry (" + minExpiry + ")");
        }

        BankGuarantee bg = new BankGuarantee();
        bg.assignScope(scope, sessionId);
        bg.setAssetId(asset.getId());
        bg.setInstrumentNumber(instrumentNumber);
        bg.setIssuingBank(issuingBank);
        bg.setAmountInr(amountInr);
        bg.setIssueDate(issueDate);
        bg.setExpiryDate(expiryDate);
        bg.setTrancheScope(trancheScope != null ? trancheScope : "PERFORMANCE_DLP");
        bg.setStatus("ACTIVE");
        BankGuarantee saved = bankGuaranteeRepository.save(bg);

        auditChainService.appendEvent(scope, sessionId, "BANK_GUARANTEE", String.valueOf(saved.getId()),
                "BG_REGISTERED", actorEmail, actorRole,
                Map.of("assetCode", asset.getAssetCode(), "instrument", instrumentNumber, "expiryDate", expiryDate.toString()));
        return saved;
    }

    @Transactional
    public RetentionRelease releaseTranche(WorkspaceScope scope,
                                           String sessionId,
                                           Long assetId,
                                           String tranche,
                                           BigDecimal amountInr,
                                           BigDecimal gstReconciledInr,
                                           BigDecimal tdsReconciledInr,
                                           String gstCertificateRef,
                                           String tdsCertificateRef,
                                           MultipartFile finalCompletionCert,
                                           Long actorUserId,
                                           String actorEmail,
                                           String actorRole) {
        if (gstReconciledInr == null || tdsReconciledInr == null
                || gstCertificateRef == null || gstCertificateRef.isBlank()
                || tdsCertificateRef == null || tdsCertificateRef.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Explicit GST and TDS prior-deduction reconciliation fields and certificate references are mandatory");
        }
        if (!"TRANCHE_1".equals(tranche) && !"TRANCHE_2".equals(tranche)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Tranche must be TRANCHE_1 or TRANCHE_2");
        }

        Asset asset = assetRepository.findByIdInScope(assetId, scope, sessionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Asset not found in scope"));

        if (amountInr.compareTo(asset.getLockedRetentionInr()) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Release claim exceeds locked retention balance");
        }

        GovernanceMode govMode = contractRuleService.getGovernanceMode(asset.getDepartmentCode());
        long blockingTickets = defectTicketRepository.countActiveBlockingTickets(asset.getId(), scope.name(), sessionId);
        if (blockingTickets > 0 && govMode == GovernanceMode.ENFORCED_LOCK) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Retention release blocked by ENFORCED_LOCK: " + blockingTickets + " active defect ticket(s) unresolved");
        }

        String fccKey = null;
        Long dscSigId = null;

        if ("TRANCHE_2".equals(tranche)) {
            // In production, require DLP expiry date reached; in sandbox allow simulated tour release while enforcing signature & ticket clearance
            if (scope == WorkspaceScope.PRODUCTION && LocalDate.now().isBefore(asset.getWorkmanshipDlpExpiry())) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Tranche 2 release unavailable prior to DLP expiry: " + asset.getWorkmanshipDlpExpiry());
            }
            if (finalCompletionCert != null && !finalCompletionCert.isEmpty()) {
                fccKey = storageService.uploadEvidence(scope, sessionId, "fcc", finalCompletionCert, null).objectKey();
            }
            String canonicalPayload = String.join("|",
                    scope.name(),
                    String.valueOf(asset.getId()),
                    asset.getAssetCode(),
                    tranche,
                    amountInr.toPlainString(),
                    gstReconciledInr.toPlainString(),
                    tdsReconciledInr.toPlainString(),
                    gstCertificateRef,
                    tdsCertificateRef,
                    fccKey != null ? fccKey : "FCC_RECORD_ON_FILE");
            DscSignature sig = dscSigningService.signAndStore(scope, sessionId,
                    "TRANCHE_2_FCC_RELEASE", asset.getId(), canonicalPayload, actorUserId);
            dscSigId = sig.getId();
        }

        RetentionRelease release = new RetentionRelease();
        release.assignScope(scope, sessionId);
        release.setAssetId(asset.getId());
        release.setTranche(tranche);
        release.setAmountInr(amountInr);
        release.setGstReconciledInr(gstReconciledInr);
        release.setTdsReconciledInr(tdsReconciledInr);
        release.setGstCertificateRef(gstCertificateRef);
        release.setTdsCertificateRef(tdsCertificateRef);
        release.setFinalCompletionCertKey(fccKey);
        release.setDscSignatureId(dscSigId);
        release.setReleasedByUserId(actorUserId);
        RetentionRelease saved = retentionReleaseRepository.save(release);

        asset.setLockedRetentionInr(asset.getLockedRetentionInr().subtract(amountInr));
        if ("TRANCHE_1".equals(tranche)) {
            asset.setTranche1ReleasedInr(asset.getTranche1ReleasedInr().add(amountInr));
        } else {
            asset.setTranche2ReleasedInr(asset.getTranche2ReleasedInr().add(amountInr));
        }
        asset.setRetentionStatus(asset.getLockedRetentionInr().compareTo(BigDecimal.ZERO) == 0 ? "RELEASED" : "PARTIAL_RELEASED");
        assetRepository.save(asset);

        auditChainService.appendEvent(scope, sessionId, "RETENTION_RELEASE", String.valueOf(saved.getId()),
                tranche + "_RELEASED", actorEmail, actorRole,
                Map.of("assetCode", asset.getAssetCode(), "amountInr", amountInr,
                        "gstRef", gstCertificateRef, "tdsRef", tdsCertificateRef,
                        "dscSignatureId", dscSigId != null ? dscSigId : 0L));
        return saved;
    }

    public LedgerSummary getAssetLedger(WorkspaceScope scope, String sessionId, Long assetId) {
        Asset asset = assetRepository.findByIdInScope(assetId, scope, sessionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Asset not found"));
        List<RaBill> bills = raBillRepository.findByAssetInScope(assetId, scope, sessionId);
        List<BankGuarantee> bgs = bankGuaranteeRepository.findByAssetInScope(assetId, scope, sessionId);
        List<RetentionRelease> releases = retentionReleaseRepository.findByAssetInScope(assetId, scope, sessionId);
        return new LedgerSummary(asset.getAssetCode(), asset.getLockedRetentionInr(),
                asset.getTranche1ReleasedInr(), asset.getTranche2ReleasedInr(),
                asset.getRetentionStatus(), bills, bgs, releases);
    }

    public record LedgerSummary(String assetCode, BigDecimal lockedRetentionInr,
                                BigDecimal tranche1ReleasedInr, BigDecimal tranche2ReleasedInr,
                                String retentionStatus, List<RaBill> raBills,
                                List<BankGuarantee> bankGuarantees, List<RetentionRelease> releases) {}
}
