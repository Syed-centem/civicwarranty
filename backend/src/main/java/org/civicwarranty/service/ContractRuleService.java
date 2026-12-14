package org.civicwarranty.service;

import org.civicwarranty.controller.ApiException;
import org.civicwarranty.domain.*;
import org.civicwarranty.repository.ContractTemplateRepository;
import org.civicwarranty.repository.DepartmentGovernanceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
public class ContractRuleService {

    private final ContractTemplateRepository templateRepository;
    private final DepartmentGovernanceRepository governanceRepository;
    private final AuditChainService auditChainService;

    public ContractRuleService(ContractTemplateRepository templateRepository,
                               DepartmentGovernanceRepository governanceRepository,
                               AuditChainService auditChainService) {
        this.templateRepository = templateRepository;
        this.governanceRepository = governanceRepository;
        this.auditChainService = auditChainService;
    }

    public List<ContractTemplate> listTemplates() {
        return templateRepository.findAll();
    }

    public ContractTemplate getTemplate(String code) {
        return templateRepository.findByCode(code)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Unknown contract template: " + code));
    }

    public LocalDate computeDlpExpiry(String templateCode,
                                      AssetType assetType,
                                      BigDecimal sanctionedCostInr,
                                      LocalDate certifiedCompletionDate,
                                      Integer customDnpMonths,
                                      boolean structuralWork) {
        ContractTemplate tpl = getTemplate(templateCode);
        int months = tpl.getStandardDlpMonths();

        if (tpl.isCustomizableDnp() && customDnpMonths != null && customDnpMonths > 0) {
            months = customDnpMonths;
        } else if (structuralWork && tpl.getStructuralDlpMonths() != null) {
            months = tpl.getStructuralDlpMonths();
        } else if (assetType != AssetType.ROAD
                && tpl.getMinorNonRoadDlpMonths() != null
                && tpl.getMinorCostThresholdInr() != null
                && sanctionedCostInr.compareTo(tpl.getMinorCostThresholdInr()) <= 0) {
            months = tpl.getMinorNonRoadDlpMonths();
        }
        return certifiedCompletionDate.plusMonths(months);
    }

    @Transactional
    public ContractTemplate upsertTemplate(String code,
                                           String name,
                                           String description,
                                           int standardDlpMonths,
                                           Integer minorNonRoadDlpMonths,
                                           BigDecimal minorCostThresholdInr,
                                           Integer structuralDlpMonths,
                                           Integer maintenanceScheduleMonths,
                                           int performanceSecurityBufferDays,
                                           boolean customizableDnp,
                                           int defaultNoticeWindowDays,
                                           User actor) {
        ContractTemplate tpl = templateRepository.findByCode(code).orElseGet(ContractTemplate::new);
        tpl.setCode(code.trim().toUpperCase());
        tpl.setName(name);
        tpl.setDescription(description);
        tpl.setStandardDlpMonths(standardDlpMonths);
        tpl.setMinorNonRoadDlpMonths(minorNonRoadDlpMonths);
        tpl.setMinorCostThresholdInr(minorCostThresholdInr);
        tpl.setStructuralDlpMonths(structuralDlpMonths);
        tpl.setMaintenanceScheduleMonths(maintenanceScheduleMonths);
        tpl.setPerformanceSecurityBufferDays(performanceSecurityBufferDays);
        tpl.setCustomizableDnp(customizableDnp);
        tpl.setDefaultNoticeWindowDays(defaultNoticeWindowDays);
        ContractTemplate saved = templateRepository.save(tpl);

        auditChainService.appendEvent(WorkspaceScope.PRODUCTION, null, "CONTRACT_TEMPLATE", saved.getCode(),
                "TEMPLATE_UPSERTED", actor.getEmail(), actor.getRole().getName().name(),
                Map.of("standardDlpMonths", standardDlpMonths, "noticeWindowDays", defaultNoticeWindowDays));
        return saved;
    }

    public List<DepartmentGovernance> listGovernanceModes() {
        return governanceRepository.findAll();
    }

    public GovernanceMode getGovernanceMode(String departmentCode) {
        return governanceRepository.findByDepartmentCode(departmentCode)
                .map(DepartmentGovernance::getGovernanceMode)
                .orElse(GovernanceMode.ENFORCED_LOCK);
    }

    @Transactional
    public DepartmentGovernance updateGovernanceMode(String departmentCode, GovernanceMode mode, User actor) {
        DepartmentGovernance dg = governanceRepository.findByDepartmentCode(departmentCode)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Department not found: " + departmentCode));
        dg.setGovernanceMode(mode);
        dg.setUpdatedByUserId(actor.getId());
        DepartmentGovernance saved = governanceRepository.save(dg);

        auditChainService.appendEvent(WorkspaceScope.PRODUCTION, null, "DEPARTMENT_GOVERNANCE", departmentCode,
                "GOVERNANCE_MODE_UPDATED", actor.getEmail(), actor.getRole().getName().name(),
                Map.of("mode", mode.name()));
        return saved;
    }
}
