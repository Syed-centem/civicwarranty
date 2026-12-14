package org.civicwarranty.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "sandbox_sessions")
public class SandboxSession {

    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "target_email", nullable = false, length = 255)
    private String targetEmail;

    @Column(name = "current_step", nullable = false)
    private int currentStep = 1;

    @Column(name = "active_role_lens", nullable = false, length = 32)
    private String activeRoleLens = "CITIZEN";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTargetEmail() { return targetEmail; }
    public void setTargetEmail(String targetEmail) { this.targetEmail = targetEmail; }
    public int getCurrentStep() { return currentStep; }
    public void setCurrentStep(int currentStep) { this.currentStep = currentStep; }
    public String getActiveRoleLens() { return activeRoleLens; }
    public void setActiveRoleLens(String activeRoleLens) { this.activeRoleLens = activeRoleLens; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
}
