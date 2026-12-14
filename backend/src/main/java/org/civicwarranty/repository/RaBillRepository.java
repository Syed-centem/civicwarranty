package org.civicwarranty.repository;

import org.civicwarranty.domain.RaBill;
import org.civicwarranty.domain.WorkspaceScope;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface RaBillRepository extends JpaRepository<RaBill, Long> {

    @Query("""
            SELECT r FROM RaBill r
            WHERE r.assetId = :assetId
              AND r.workspaceScope = :scope
              AND ((:sessionId IS NULL AND r.sandboxSessionId IS NULL) OR r.sandboxSessionId = :sessionId)
            ORDER BY r.billDate ASC
            """)
    List<RaBill> findByAssetInScope(@Param("assetId") Long assetId,
                                    @Param("scope") WorkspaceScope scope,
                                    @Param("sessionId") String sessionId);

    @Modifying
    @Query("DELETE FROM RaBill r WHERE r.workspaceScope = 'SANDBOX' AND r.sandboxSessionId = :sessionId")
    void deleteBySandboxSessionId(@Param("sessionId") String sessionId);
}
