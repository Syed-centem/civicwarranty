package org.civicwarranty.repository;

import org.civicwarranty.domain.RetentionRelease;
import org.civicwarranty.domain.WorkspaceScope;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface RetentionReleaseRepository extends JpaRepository<RetentionRelease, Long> {

    @Query("""
            SELECT rr FROM RetentionRelease rr
            WHERE rr.assetId = :assetId
              AND rr.workspaceScope = :scope
              AND ((:sessionId IS NULL AND rr.sandboxSessionId IS NULL) OR rr.sandboxSessionId = :sessionId)
            ORDER BY rr.releasedAt ASC
            """)
    List<RetentionRelease> findByAssetInScope(@Param("assetId") Long assetId,
                                              @Param("scope") WorkspaceScope scope,
                                              @Param("sessionId") String sessionId);

    @Modifying
    @Query("DELETE FROM RetentionRelease rr WHERE rr.workspaceScope = 'SANDBOX' AND rr.sandboxSessionId = :sessionId")
    void deleteBySandboxSessionId(@Param("sessionId") String sessionId);
}
