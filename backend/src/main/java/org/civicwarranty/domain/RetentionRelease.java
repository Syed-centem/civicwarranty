package org.civicwarranty.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "retention_releases")
public class RetentionRelease extends ScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "asset_id", nullable = false)
    private Long assetId;

    @Column(nullable = false, length = 16)
    private String tranche;

    @Column(name = "amount_inr", nullable = false, precision = 16, scale = 2)
    private BigDecimal amountInr;

    @Column(name = "gst_reconciled_inr", nullable = false, precision = 16, scale = 2)
    private BigDecimal gstReconciledInr;

    @Column(name = "tds_reconciled_inr", nullable = false, precision = 16, scale = 2)
    private BigDecimal tdsReconciledInr;

    @Column(name = "gst_certificate_ref", nullable = false, length = 128)
    private String gstCertificateRef;

    @Column(name = "tds_certificate_ref", nullable = false, length = 128)
    private String tdsCertificateRef;

    @Column(name = "final_completion_cert_key", length = 512)
    private String finalCompletionCertKey;

    @Column(name = "dsc_signature_id")
    private Long dscSignatureId;

    @Column(name = "released_by_user_id")
    private Long releasedByUserId;

    @Column(name = "released_at", nullable = false, updatable = false)
    private Instant releasedAt = Instant.now();

    public Long getId() { return id; }
    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }
    public String getTranche() { return tranche; }
    public void setTranche(String tranche) { this.tranche = tranche; }
    public BigDecimal getAmountInr() { return amountInr; }
    public void setAmountInr(BigDecimal amountInr) { this.amountInr = amountInr; }
    public BigDecimal getGstReconciledInr() { return gstReconciledInr; }
    public void setGstReconciledInr(BigDecimal gstReconciledInr) { this.gstReconciledInr = gstReconciledInr; }
    public BigDecimal getTdsReconciledInr() { return tdsReconciledInr; }
    public void setTdsReconciledInr(BigDecimal tdsReconciledInr) { this.tdsReconciledInr = tdsReconciledInr; }
    public String getGstCertificateRef() { return gstCertificateRef; }
    public void setGstCertificateRef(String gstCertificateRef) { this.gstCertificateRef = gstCertificateRef; }
    public String getTdsCertificateRef() { return tdsCertificateRef; }
    public void setTdsCertificateRef(String tdsCertificateRef) { this.tdsCertificateRef = tdsCertificateRef; }
    public String getFinalCompletionCertKey() { return finalCompletionCertKey; }
    public void setFinalCompletionCertKey(String finalCompletionCertKey) { this.finalCompletionCertKey = finalCompletionCertKey; }
    public Long getDscSignatureId() { return dscSignatureId; }
    public void setDscSignatureId(Long dscSignatureId) { this.dscSignatureId = dscSignatureId; }
    public Long getReleasedByUserId() { return releasedByUserId; }
    public void setReleasedByUserId(Long releasedByUserId) { this.releasedByUserId = releasedByUserId; }
    public Instant getReleasedAt() { return releasedAt; }
}
