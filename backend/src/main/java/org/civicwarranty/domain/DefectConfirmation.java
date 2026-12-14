package org.civicwarranty.domain;

import jakarta.persistence.*;
import org.locationtech.jts.geom.Point;

import java.time.Instant;

@Entity
@Table(name = "defect_confirmations")
public class DefectConfirmation extends ScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ticket_id", nullable = false)
    private Long ticketId;

    @Column(nullable = false, columnDefinition = "POINT NOT NULL SRID 4326")
    private Point location;

    @Column(name = "gps_accuracy_meters")
    private Double gpsAccuracyMeters;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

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

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public Long getTicketId() { return ticketId; }
    public void setTicketId(Long ticketId) { this.ticketId = ticketId; }
    public Point getLocation() { return location; }
    public void setLocation(Point location) { this.location = location; }
    public Double getGpsAccuracyMeters() { return gpsAccuracyMeters; }
    public void setGpsAccuracyMeters(Double gpsAccuracyMeters) { this.gpsAccuracyMeters = gpsAccuracyMeters; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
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
    public Instant getCreatedAt() { return createdAt; }
}
