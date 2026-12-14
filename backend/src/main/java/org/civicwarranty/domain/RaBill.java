package org.civicwarranty.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "ra_bills")
public class RaBill extends ScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "asset_id", nullable = false)
    private Long assetId;

    @Column(name = "bill_number", nullable = false, length = 64)
    private String billNumber;

    @Column(name = "bill_date", nullable = false)
    private LocalDate billDate;

    @Column(name = "gross_amount_inr", nullable = false, precision = 16, scale = 2)
    private BigDecimal grossAmountInr;

    @Column(name = "retention_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal retentionPct;

    @Column(name = "retention_deducted_inr", nullable = false, precision = 16, scale = 2)
    private BigDecimal retentionDeductedInr;

    @Column(name = "gst_deducted_inr", nullable = false, precision = 16, scale = 2)
    private BigDecimal gstDeductedInr = BigDecimal.ZERO;

    @Column(name = "tds_deducted_inr", nullable = false, precision = 16, scale = 2)
    private BigDecimal tdsDeductedInr = BigDecimal.ZERO;

    @Column(name = "net_payable_inr", nullable = false, precision = 16, scale = 2)
    private BigDecimal netPayableInr;

    @Column(name = "tranche_target", nullable = false, length = 16)
    private String trancheTarget = "TRANCHE_1";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }
    public String getBillNumber() { return billNumber; }
    public void setBillNumber(String billNumber) { this.billNumber = billNumber; }
    public LocalDate getBillDate() { return billDate; }
    public void setBillDate(LocalDate billDate) { this.billDate = billDate; }
    public BigDecimal getGrossAmountInr() { return grossAmountInr; }
    public void setGrossAmountInr(BigDecimal grossAmountInr) { this.grossAmountInr = grossAmountInr; }
    public BigDecimal getRetentionPct() { return retentionPct; }
    public void setRetentionPct(BigDecimal retentionPct) { this.retentionPct = retentionPct; }
    public BigDecimal getRetentionDeductedInr() { return retentionDeductedInr; }
    public void setRetentionDeductedInr(BigDecimal retentionDeductedInr) { this.retentionDeductedInr = retentionDeductedInr; }
    public BigDecimal getGstDeductedInr() { return gstDeductedInr; }
    public void setGstDeductedInr(BigDecimal gstDeductedInr) { this.gstDeductedInr = gstDeductedInr; }
    public BigDecimal getTdsDeductedInr() { return tdsDeductedInr; }
    public void setTdsDeductedInr(BigDecimal tdsDeductedInr) { this.tdsDeductedInr = tdsDeductedInr; }
    public BigDecimal getNetPayableInr() { return netPayableInr; }
    public void setNetPayableInr(BigDecimal netPayableInr) { this.netPayableInr = netPayableInr; }
    public String getTrancheTarget() { return trancheTarget; }
    public void setTrancheTarget(String trancheTarget) { this.trancheTarget = trancheTarget; }
    public Instant getCreatedAt() { return createdAt; }
}
