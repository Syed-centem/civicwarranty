package org.civicwarranty.domain;

import jakarta.persistence.*;
import org.locationtech.jts.geom.Point;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "defect_tickets")
public class DefectTicket extends ScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ticket_code", nullable = false, length = 64)
    private String ticketCode;

    @Column(name = "asset_id", nullable = false)
    private Long assetId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "language_code", nullable = false, length = 8)
    private String languageCode = "en";

    @Column(nullable = false, columnDefinition = "POINT NOT NULL SRID 4326")
    private Point location;

    @Column(name = "gps_accuracy_meters")
    private Double gpsAccuracyMeters;

    @Column(name = "photo_object_key", length = 512)
    private String photoObjectKey;

    @Column(name = "photo_sha256", length = 64)
    private String photoSha256;

    @Column(name = "client_sha256", length = 64)
    private String clientSha256;

    @Column(name = "reporter_name", length = 150)
    private String reporterName;

    @Column(name = "reporter_contact", length = 255)
    private String reporterContact;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private DefectAttribution attribution = DefectAttribution.UNCLASSIFIED;

    @Column(name = "intersecting_permit_id")
    private Long intersectingPermitId;

    @Column(name = "override_reason_code", length = 64)
    private String overrideReasonCode;

    @Column(name = "override_notes", length = 500)
    private String overrideNotes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private DefectState state = DefectState.LOCKED;

    @Column(name = "notice_window_days", nullable = false)
    private int noticeWindowDays = 14;

    @Column(name = "notice_issued_at")
    private Instant noticeIssuedAt;

    @Column(name = "notice_due_at")
    private Instant noticeDueAt;

    @Column(name = "joint_inspection_notes", columnDefinition = "TEXT")
    private String jointInspectionNotes;

    @Column(name = "joint_inspection_at")
    private Instant jointInspectionAt;

    @Column(name = "repair_photo_object_key", length = 512)
    private String repairPhotoObjectKey;

    @Column(name = "repair_photo_sha256", length = 64)
    private String repairPhotoSha256;

    @Column(name = "repair_lat")
    private Double repairLat;

    @Column(name = "repair_lng")
    private Double repairLng;

    @Column(name = "repair_submitted_at")
    private Instant repairSubmittedAt;

    @Column(name = "rectification_cost_inr", nullable = false, precision = 16, scale = 2)
    private BigDecimal rectificationCostInr = BigDecimal.ZERO;

    @Column(name = "confirmation_count", nullable = false)
    private int confirmationCount = 1;

    @Column(name = "verified_by_user_id")
    private Long verifiedByUserId;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "dsc_signature_id")
    private Long dscSignatureId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    void onUpdate() { this.updatedAt = Instant.now(); }

    public Long getId() { return id; }
    public String getTicketCode() { return ticketCode; }
    public void setTicketCode(String ticketCode) { this.ticketCode = ticketCode; }
    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getLanguageCode() { return languageCode; }
    public void setLanguageCode(String languageCode) { this.languageCode = languageCode; }
    public Point getLocation() { return location; }
    public void setLocation(Point location) { this.location = location; }
    public Double getGpsAccuracyMeters() { return gpsAccuracyMeters; }
    public void setGpsAccuracyMeters(Double gpsAccuracyMeters) { this.gpsAccuracyMeters = gpsAccuracyMeters; }
    public String getPhotoObjectKey() { return photoObjectKey; }
    public void setPhotoObjectKey(String photoObjectKey) { this.photoObjectKey = photoObjectKey; }
    public String getPhotoSha256() { return photoSha256; }
    public void setPhotoSha256(String photoSha256) { this.photoSha256 = photoSha256; }
    public String getClientSha256() { return clientSha256; }
    public void setClientSha256(String clientSha256) { this.clientSha256 = clientSha256; }
    public String getReporterName() { return reporterName; }
    public void setReporterName(String reporterName) { this.reporterName = reporterName; }
    public String getReporterContact() { return reporterContact; }
    public void setReporterContact(String reporterContact) { this.reporterContact = reporterContact; }
    public DefectAttribution getAttribution() { return attribution; }
    public void setAttribution(DefectAttribution attribution) { this.attribution = attribution; }
    public Long getIntersectingPermitId() { return intersectingPermitId; }
    public void setIntersectingPermitId(Long intersectingPermitId) { this.intersectingPermitId = intersectingPermitId; }
    public String getOverrideReasonCode() { return overrideReasonCode; }
    public void setOverrideReasonCode(String overrideReasonCode) { this.overrideReasonCode = overrideReasonCode; }
    public String getOverrideNotes() { return overrideNotes; }
    public void setOverrideNotes(String overrideNotes) { this.overrideNotes = overrideNotes; }
    public DefectState getState() { return state; }
    public void setState(DefectState state) { this.state = state; }
    public int getNoticeWindowDays() { return noticeWindowDays; }
    public void setNoticeWindowDays(int noticeWindowDays) { this.noticeWindowDays = noticeWindowDays; }
    public Instant getNoticeIssuedAt() { return noticeIssuedAt; }
    public void setNoticeIssuedAt(Instant noticeIssuedAt) { this.noticeIssuedAt = noticeIssuedAt; }
    public Instant getNoticeDueAt() { return noticeDueAt; }
    public void setNoticeDueAt(Instant noticeDueAt) { this.noticeDueAt = noticeDueAt; }
    public String getJointInspectionNotes() { return jointInspectionNotes; }
    public void setJointInspectionNotes(String jointInspectionNotes) { this.jointInspectionNotes = jointInspectionNotes; }
    public Instant getJointInspectionAt() { return jointInspectionAt; }
    public void setJointInspectionAt(Instant jointInspectionAt) { this.jointInspectionAt = jointInspectionAt; }
    public String getRepairPhotoObjectKey() { return repairPhotoObjectKey; }
    public void setRepairPhotoObjectKey(String repairPhotoObjectKey) { this.repairPhotoObjectKey = repairPhotoObjectKey; }
    public String getRepairPhotoSha256() { return repairPhotoSha256; }
    public void setRepairPhotoSha256(String repairPhotoSha256) { this.repairPhotoSha256 = repairPhotoSha256; }
    public Double getRepairLat() { return repairLat; }
    public void setRepairLat(Double repairLat) { this.repairLat = repairLat; }
    public Double getRepairLng() { return repairLng; }
    public void setRepairLng(Double repairLng) { this.repairLng = repairLng; }
    public Instant getRepairSubmittedAt() { return repairSubmittedAt; }
    public void setRepairSubmittedAt(Instant repairSubmittedAt) { this.repairSubmittedAt = repairSubmittedAt; }
    public BigDecimal getRectificationCostInr() { return rectificationCostInr; }
    public void setRectificationCostInr(BigDecimal rectificationCostInr) { this.rectificationCostInr = rectificationCostInr; }
    public int getConfirmationCount() { return confirmationCount; }
    public void setConfirmationCount(int confirmationCount) { this.confirmationCount = confirmationCount; }
    public Long getVerifiedByUserId() { return verifiedByUserId; }
    public void setVerifiedByUserId(Long verifiedByUserId) { this.verifiedByUserId = verifiedByUserId; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(Instant verifiedAt) { this.verifiedAt = verifiedAt; }
    public Long getDscSignatureId() { return dscSignatureId; }
    public void setDscSignatureId(Long dscSignatureId) { this.dscSignatureId = dscSignatureId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
