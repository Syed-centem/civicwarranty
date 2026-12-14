package org.civicwarranty.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.civicwarranty.domain.ContractTemplate;
import org.civicwarranty.domain.DepartmentGovernance;
import org.civicwarranty.domain.GovernanceMode;
import org.civicwarranty.domain.User;
import org.civicwarranty.service.AuthService;
import org.civicwarranty.service.ContractRuleService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
public class AdminController {

    private final AuthService authService;
    private final ContractRuleService contractRuleService;

    public AdminController(AuthService authService, ContractRuleService contractRuleService) {
        this.authService = authService;
        this.contractRuleService = contractRuleService;
    }

    @GetMapping("/api/admin/users/pending")
    @PreAuthorize("hasRole('AUDITOR')")
    public List<AuthService.UserSummary> listPendingUsers() {
        return authService.listPendingApprovals();
    }

    @PostMapping("/api/admin/users/{id}/approve")
    @PreAuthorize("hasRole('AUDITOR')")
    public AuthService.UserSummary approveUser(@PathVariable Long id, @AuthenticationPrincipal User actor) {
        return authService.approveUser(id, actor);
    }

    @GetMapping("/api/contracts/templates")
    public List<ContractTemplate> listTemplates() {
        return contractRuleService.listTemplates();
    }

    @PutMapping("/api/contracts/templates/{code}")
    @PreAuthorize("hasRole('AUDITOR')")
    public ContractTemplate upsertTemplate(@PathVariable String code,
                                           @Valid @RequestBody UpsertTemplateRequest req,
                                           @AuthenticationPrincipal User actor) {
        return contractRuleService.upsertTemplate(
                code, req.name(), req.description(), req.standardDlpMonths(),
                req.minorNonRoadDlpMonths(), req.minorCostThresholdInr(),
                req.structuralDlpMonths(), req.maintenanceScheduleMonths(),
                req.performanceSecurityBufferDays(), req.customizableDnp(),
                req.defaultNoticeWindowDays(), actor);
    }

    @GetMapping("/api/governance/departments")
    public List<DepartmentGovernance> listGovernanceModes() {
        return contractRuleService.listGovernanceModes();
    }

    @PutMapping("/api/governance/departments/{departmentCode}")
    @PreAuthorize("hasRole('AUDITOR')")
    public DepartmentGovernance updateGovernance(@PathVariable String departmentCode,
                                                 @Valid @RequestBody UpdateGovernanceRequest req,
                                                 @AuthenticationPrincipal User actor) {
        return contractRuleService.updateGovernanceMode(departmentCode, req.governanceMode(), actor);
    }

    public record UpsertTemplateRequest(
            @NotBlank String name,
            @NotBlank String description,
            @Min(1) int standardDlpMonths,
            Integer minorNonRoadDlpMonths,
            BigDecimal minorCostThresholdInr,
            Integer structuralDlpMonths,
            Integer maintenanceScheduleMonths,
            @Min(0) int performanceSecurityBufferDays,
            boolean customizableDnp,
            @Min(14) int defaultNoticeWindowDays
    ) {}

    public record UpdateGovernanceRequest(@NotNull GovernanceMode governanceMode) {}
}
