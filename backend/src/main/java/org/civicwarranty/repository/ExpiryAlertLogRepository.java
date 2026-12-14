package org.civicwarranty.repository;

import org.civicwarranty.domain.ExpiryAlertLog;
import org.civicwarranty.domain.WorkspaceScope;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExpiryAlertLogRepository extends JpaRepository<ExpiryAlertLog, Long> {
    boolean existsByWorkspaceScopeAndTargetTypeAndTargetIdAndThresholdDays(
            WorkspaceScope scope, String targetType, Long targetId, int thresholdDays);

    @Modifying
    @Query("DELETE FROM ExpiryAlertLog e WHERE e.workspaceScope = 'SANDBOX' AND e.sandboxSessionId = :sessionId")
    void deleteBySandboxSessionId(@Param("sessionId") String sessionId);
}
