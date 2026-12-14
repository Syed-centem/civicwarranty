package org.civicwarranty.domain;

import jakarta.persistence.*;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Point;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "assets")
public class Asset extends ScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "asset_code", nullable = false, length = 64)
    private String assetCode;

    @Column(nullable = false, length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "asset_type", nullable = false, length = 32)
    private AssetType assetType;

    @Column(name = "department_code", nullable = false, length = 64)
    private String departmentCode;

    @Column(name = "ward_code", nullable = false, length = 64)
    private String wardCode;

    @Column(name = "zone_code", nullable = false, length = 64)
    private String zoneCode;

    @Column(name = "contractor_name", nullable = false, length = 200)
    private String contractorName;

    @Column(name = "contractor_reg_no", nullable = false, length = 64)
    private String contractorRegNo;

    @Column(name = "contractor_email", nullable = false, length = 255)
    private String contractorEmail;

    @Column(name = "contract_template_code", nullable = false, length = 64)
    private String contractTemplateCode;

    @Column(name = "sanctioned_cost_inr", nullable = false, precision = 16, scale = 2)
    private BigDecimal sanctionedCostInr;

    @Column(name = "length_km", nullable = false, precision = 10, scale = 3)
    private BigDecimal lengthKm = BigDecimal.ZERO;

    @Column(nullable = false, columnDefinition = "GEOMETRY NOT NULL SRID 4326")
    private Geometry geometry;

    @Column(nullable = false, columnDefinition = "POINT NOT NULL SRID 4326")
    private Point centroid;

    @Column(name = "completion_cert_object_key", length = 512)
    private String completionCertObjectKey;

    @Column(name = "completion_cert_sha256", length = 64)
    private String completionCertSha256;

    @Column(name = "phased_handover_dates_json", columnDefinition = "JSON")
    private String phasedHandoverDatesJson;

    @Column(name = "certified_completion_date", nullable = false)
    private LocalDate certifiedCompletionDate;

    @Column(name = "workmanship_dlp_expiry", nullable = false)
    private LocalDate workmanshipDlpExpiry;

    @Column(name = "specialist_bonds_json", columnDefinition = "JSON")
    private String specialistBondsJson;

    @Column(name = "retention_rate_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal retentionRatePct = new BigDecimal("5.00");

    @Column(name = "locked_retention_inr", nullable = false, precision = 16, scale = 2)
    private BigDecimal lockedRetentionInr = BigDecimal.ZERO;

    @Column(name = "tranche1_released_inr", nullable = false, precision = 16, scale = 2)
    private BigDecimal tranche1ReleasedInr = BigDecimal.ZERO;

    @Column(name = "tranche2_released_inr", nullable = false, precision = 16, scale = 2)
    private BigDecimal tranche2ReleasedInr = BigDecimal.ZERO;

    @Column(name = "retention_status", nullable = false, length = 32)
    private String retentionStatus = "LOCKED";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    void onUpdate() { this.updatedAt = Instant.now(); }

    public Long getId() { return id; }
    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) { this.assetCode = assetCode; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public AssetType getAssetType() { return assetType; }
    public void setAssetType(AssetType assetType) { this.assetType = assetType; }
    public String getDepartmentCode() { return departmentCode; }
    public void setDepartmentCode(String departmentCode) { this.departmentCode = departmentCode; }
    public String getWardCode() { return wardCode; }
    public void setWardCode(String wardCode) { this.wardCode = wardCode; }
    public String getZoneCode() { return zoneCode; }
    public void setZoneCode(String zoneCode) { this.zoneCode = zoneCode; }
    public String getContractorName() { return contractorName; }
    public void setContractorName(String contractorName) { this.contractorName = contractorName; }
    public String getContractorRegNo() { return contractorRegNo; }
    public void setContractorRegNo(String contractorRegNo) { this.contractorRegNo = contractorRegNo; }
    public String getContractorEmail() { return contractorEmail; }
    public void setContractorEmail(String contractorEmail) { this.contractorEmail = contractorEmail; }
    public String getContractTemplateCode() { return contractTemplateCode; }
    public void setContractTemplateCode(String contractTemplateCode) { this.contractTemplateCode = contractTemplateCode; }
    public BigDecimal getSanctionedCostInr() { return sanctionedCostInr; }
    public void setSanctionedCostInr(BigDecimal sanctionedCostInr) { this.sanctionedCostInr = sanctionedCostInr; }
    public BigDecimal getLengthKm() { return lengthKm; }
    public void setLengthKm(BigDecimal lengthKm) { this.lengthKm = lengthKm; }
    public Geometry getGeometry() { return geometry; }
    public void setGeometry(Geometry geometry) { this.geometry = geometry; }
    public Point getCentroid() { return centroid; }
    public void setCentroid(Point centroid) { this.centroid = centroid; }
    public String getCompletionCertObjectKey() { return completionCertObjectKey; }
    public void setCompletionCertObjectKey(String completionCertObjectKey) { this.completionCertObjectKey = completionCertObjectKey; }
    public String getCompletionCertSha256() { return completionCertSha256; }
    public void setCompletionCertSha256(String completionCertSha256) { this.completionCertSha256 = completionCertSha256; }
    public String getPhasedHandoverDatesJson() { return phasedHandoverDatesJson; }
    public void setPhasedHandoverDatesJson(String phasedHandoverDatesJson) { this.phasedHandoverDatesJson = phasedHandoverDatesJson; }
    public LocalDate getCertifiedCompletionDate() { return certifiedCompletionDate; }
    public void setCertifiedCompletionDate(LocalDate certifiedCompletionDate) { this.certifiedCompletionDate = certifiedCompletionDate; }
    public LocalDate getWorkmanshipDlpExpiry() { return workmanshipDlpExpiry; }
    public void setWorkmanshipDlpExpiry(LocalDate workmanshipDlpExpiry) { this.workmanshipDlpExpiry = workmanshipDlpExpiry; }
    public String getSpecialistBondsJson() { return specialistBondsJson; }
    public void setSpecialistBondsJson(String specialistBondsJson) { this.specialistBondsJson = specialistBondsJson; }
    public BigDecimal getRetentionRatePct() { return retentionRatePct; }
    public void setRetentionRatePct(BigDecimal retentionRatePct) { this.retentionRatePct = retentionRatePct; }
    public BigDecimal getLockedRetentionInr() { return lockedRetentionInr; }
    public void setLockedRetentionInr(BigDecimal lockedRetentionInr) { this.lockedRetentionInr = lockedRetentionInr; }
    public BigDecimal getTranche1ReleasedInr() { return tranche1ReleasedInr; }
    public void setTranche1ReleasedInr(BigDecimal tranche1ReleasedInr) { this.tranche1ReleasedInr = tranche1ReleasedInr; }
    public BigDecimal getTranche2ReleasedInr() { return tranche2ReleasedInr; }
    public void setTranche2ReleasedInr(BigDecimal tranche2ReleasedInr) { this.tranche2ReleasedInr = tranche2ReleasedInr; }
    public String getRetentionStatus() { return retentionStatus; }
    public void setRetentionStatus(String retentionStatus) { this.retentionStatus = retentionStatus; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
