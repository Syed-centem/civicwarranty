package org.civicwarranty.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MappedSuperclass;

@MappedSuperclass
public abstract class ScopedEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "workspace_scope", nullable = false, length = 16)
    private WorkspaceScope workspaceScope = WorkspaceScope.PRODUCTION;

    @Column(name = "sandbox_session_id", length = 64)
    private String sandboxSessionId;

    public WorkspaceScope getWorkspaceScope() {
        return workspaceScope;
    }

    public void setWorkspaceScope(WorkspaceScope workspaceScope) {
        this.workspaceScope = workspaceScope;
    }

    public String getSandboxSessionId() {
        return sandboxSessionId;
    }

    public void setSandboxSessionId(String sandboxSessionId) {
        this.sandboxSessionId = sandboxSessionId;
    }

    public void assignScope(WorkspaceScope scope, String sessionId) {
        this.workspaceScope = scope;
        this.sandboxSessionId = (scope == WorkspaceScope.SANDBOX) ? sessionId : null;
    }
}
