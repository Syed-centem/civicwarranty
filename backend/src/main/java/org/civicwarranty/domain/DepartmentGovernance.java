package org.civicwarranty.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "department_governance")
public class DepartmentGovernance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "department_code", nullable = false, unique = true, length = 64)
    private String departmentCode;

    @Column(name = "department_name", nullable = false, length = 150)
    private String departmentName;

    @Enumerated(EnumType.STRING)
    @Column(name = "governance_mode", nullable = false, length = 32)
    private GovernanceMode governanceMode = GovernanceMode.ENFORCED_LOCK;

    @Column(name = "updated_by_user_id")
    private Long updatedByUserId;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    void onUpdate() { this.updatedAt = Instant.now(); }

    public Long getId() { return id; }
    public String getDepartmentCode() { return departmentCode; }
    public void setDepartmentCode(String departmentCode) { this.departmentCode = departmentCode; }
    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
    public GovernanceMode getGovernanceMode() { return governanceMode; }
    public void setGovernanceMode(GovernanceMode governanceMode) { this.governanceMode = governanceMode; }
    public Long getUpdatedByUserId() { return updatedByUserId; }
    public void setUpdatedByUserId(Long updatedByUserId) { this.updatedByUserId = updatedByUserId; }
    public Instant getUpdatedAt() { return updatedAt; }
}
