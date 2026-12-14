package org.civicwarranty.repository;

import org.civicwarranty.domain.AuditEvent;
import org.civicwarranty.domain.WorkspaceScope;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {

    @Query("""
            SELECT e FROM AuditEvent e
            WHERE e.workspaceScope = :scope
              AND ((:sessionId IS NULL AND e.sandboxSessionId IS NULL) OR e.sandboxSessionId = :sessionId)
            ORDER BY e.sequenceNo ASC
            """)
    List<AuditEvent> findChainInScope(@Param("scope") WorkspaceScope scope, @Param("sessionId") String sessionId);

    @Query("""
            SELECT e FROM AuditEvent e
            WHERE e.workspaceScope = :scope
              AND ((:sessionId IS NULL AND e.sandboxSessionId IS NULL) OR e.sandboxSessionId = :sessionId)
            ORDER BY e.sequenceNo DESC
            LIMIT 1
            """)
    Optional<AuditEvent> findLatestInScope(@Param("scope") WorkspaceScope scope, @Param("sessionId") String sessionId);

    @Modifying
    @Query("DELETE FROM AuditEvent e WHERE e.workspaceScope = 'SANDBOX' AND e.sandboxSessionId = :sessionId")
    void deleteBySandboxSessionId(@Param("sessionId") String sessionId);
}
