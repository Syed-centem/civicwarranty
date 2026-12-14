package org.civicwarranty.service;

import org.civicwarranty.domain.*;
import org.civicwarranty.repository.AssetRepository;
import org.civicwarranty.repository.BankGuaranteeRepository;
import org.civicwarranty.repository.ExpiryAlertLogRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class ExpiryAlertScheduler {

    private static final int[] THRESHOLDS = {45, 30};

    private final BankGuaranteeRepository bgRepository;
    private final AssetRepository assetRepository;
    private final ExpiryAlertLogRepository alertLogRepository;
    private final EmailNotificationService emailService;

    public ExpiryAlertScheduler(BankGuaranteeRepository bgRepository,
                                AssetRepository assetRepository,
                                ExpiryAlertLogRepository alertLogRepository,
                                EmailNotificationService emailService) {
        this.bgRepository = bgRepository;
        this.assetRepository = assetRepository;
        this.alertLogRepository = alertLogRepository;
        this.emailService = emailService;
    }

    @Scheduled(cron = "0 0 8 * * *")
    @Transactional
    public void runDailyExpiryAlerts() {
        LocalDate today = LocalDate.now();
        for (int days : THRESHOLDS) {
            LocalDate windowEnd = today.plusDays(days);
            processBankGuaranteeAlerts(today, windowEnd, days);
            processDlpExpiryAlerts(today, windowEnd, days);
        }
    }

    private void processBankGuaranteeAlerts(LocalDate today, LocalDate windowEnd, int thresholdDays) {
        List<BankGuarantee> expiring = bgRepository.findByWorkspaceScopeAndStatusAndExpiryDateBetween(
                WorkspaceScope.PRODUCTION, "ACTIVE", today, windowEnd);
        for (BankGuarantee bg : expiring) {
            if (alertLogRepository.existsByWorkspaceScopeAndTargetTypeAndTargetIdAndThresholdDays(
                    WorkspaceScope.PRODUCTION, "BANK_GUARANTEE", bg.getId(), thresholdDays)) {
                continue;
            }
            Asset asset = assetRepository.findByIdInScope(bg.getAssetId(), WorkspaceScope.PRODUCTION, null).orElse(null);
            if (asset == null) continue;

            String subject = "[CivicWarranty] " + thresholdDays + "-Day Bank Guarantee Expiry Alert: " + bg.getInstrumentNumber();
            String body = "Bank Guarantee " + bg.getInstrumentNumber() + " (" + bg.getIssuingBank() + ") for asset "
                    + asset.getAssetCode() + " (" + asset.getName() + ") expires on " + bg.getExpiryDate()
                    + ". Amount: INR " + bg.getAmountInr() + ". Please renew or reconcile before expiry.";
            emailService.sendScopedNotice(WorkspaceScope.PRODUCTION, null, asset.getContractorEmail(), subject, body);

            ExpiryAlertLog log = new ExpiryAlertLog();
            log.assignScope(WorkspaceScope.PRODUCTION, null);
            log.setTargetType("BANK_GUARANTEE");
            log.setTargetId(bg.getId());
            log.setThresholdDays(thresholdDays);
            log.setRecipientEmail(asset.getContractorEmail());
            log.setSubject(subject);
            alertLogRepository.save(log);
        }
    }

    private void processDlpExpiryAlerts(LocalDate today, LocalDate windowEnd, int thresholdDays) {
        List<Asset> expiring = assetRepository.findByWorkspaceScopeAndWorkmanshipDlpExpiryBetween(
                WorkspaceScope.PRODUCTION, today, windowEnd);
        for (Asset asset : expiring) {
            if (alertLogRepository.existsByWorkspaceScopeAndTargetTypeAndTargetIdAndThresholdDays(
                    WorkspaceScope.PRODUCTION, "DLP_EXPIRY", asset.getId(), thresholdDays)) {
                continue;
            }
            String subject = "[CivicWarranty] " + thresholdDays + "-Day DLP Expiry Alert: " + asset.getAssetCode();
            String body = "Defects Liability Period for asset " + asset.getAssetCode() + " (" + asset.getName()
                    + ") expires on " + asset.getWorkmanshipDlpExpiry()
                    + ". Locked retention balance: INR " + asset.getLockedRetentionInr()
                    + ". Schedule Final Completion inspection and GST/TDS reconciliation.";
            emailService.sendScopedNotice(WorkspaceScope.PRODUCTION, null, asset.getContractorEmail(), subject, body);

            ExpiryAlertLog log = new ExpiryAlertLog();
            log.assignScope(WorkspaceScope.PRODUCTION, null);
            log.setTargetType("DLP_EXPIRY");
            log.setTargetId(asset.getId());
            log.setThresholdDays(thresholdDays);
            log.setRecipientEmail(asset.getContractorEmail());
            log.setSubject(subject);
            alertLogRepository.save(log);
        }
    }
}
