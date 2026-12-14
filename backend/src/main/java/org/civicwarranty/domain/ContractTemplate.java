package org.civicwarranty.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "contract_templates")
public class ContractTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, length = 500)
    private String description;

    @Column(name = "standard_dlp_months", nullable = false)
    private int standardDlpMonths;

    @Column(name = "minor_non_road_dlp_months")
    private Integer minorNonRoadDlpMonths;

    @Column(name = "minor_cost_threshold_inr", precision = 16, scale = 2)
    private BigDecimal minorCostThresholdInr;

    @Column(name = "structural_dlp_months")
    private Integer structuralDlpMonths;

    @Column(name = "maintenance_schedule_months")
    private Integer maintenanceScheduleMonths;

    @Column(name = "performance_security_buffer_days", nullable = false)
    private int performanceSecurityBufferDays = 45;

    @Column(name = "customizable_dnp", nullable = false)
    private boolean customizableDnp = false;

    @Column(name = "default_notice_window_days", nullable = false)
    private int defaultNoticeWindowDays = 14;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    void onUpdate() { this.updatedAt = Instant.now(); }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public int getStandardDlpMonths() { return standardDlpMonths; }
    public void setStandardDlpMonths(int standardDlpMonths) { this.standardDlpMonths = standardDlpMonths; }
    public Integer getMinorNonRoadDlpMonths() { return minorNonRoadDlpMonths; }
    public void setMinorNonRoadDlpMonths(Integer minorNonRoadDlpMonths) { this.minorNonRoadDlpMonths = minorNonRoadDlpMonths; }
    public BigDecimal getMinorCostThresholdInr() { return minorCostThresholdInr; }
    public void setMinorCostThresholdInr(BigDecimal minorCostThresholdInr) { this.minorCostThresholdInr = minorCostThresholdInr; }
    public Integer getStructuralDlpMonths() { return structuralDlpMonths; }
    public void setStructuralDlpMonths(Integer structuralDlpMonths) { this.structuralDlpMonths = structuralDlpMonths; }
    public Integer getMaintenanceScheduleMonths() { return maintenanceScheduleMonths; }
    public void setMaintenanceScheduleMonths(Integer maintenanceScheduleMonths) { this.maintenanceScheduleMonths = maintenanceScheduleMonths; }
    public int getPerformanceSecurityBufferDays() { return performanceSecurityBufferDays; }
    public void setPerformanceSecurityBufferDays(int performanceSecurityBufferDays) { this.performanceSecurityBufferDays = performanceSecurityBufferDays; }
    public boolean isCustomizableDnp() { return customizableDnp; }
    public void setCustomizableDnp(boolean customizableDnp) { this.customizableDnp = customizableDnp; }
    public int getDefaultNoticeWindowDays() { return defaultNoticeWindowDays; }
    public void setDefaultNoticeWindowDays(int defaultNoticeWindowDays) { this.defaultNoticeWindowDays = defaultNoticeWindowDays; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
