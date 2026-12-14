package org.civicwarranty.repository;

import org.civicwarranty.domain.UtilityPermit;
import org.civicwarranty.domain.WorkspaceScope;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface UtilityPermitRepository extends JpaRepository<UtilityPermit, Long> {

    @Query("""
            SELECT p FROM UtilityPermit p
            WHERE p.workspaceScope = :scope
              AND ((:sessionId IS NULL AND p.sandboxSessionId IS NULL) OR p.sandboxSessionId = :sessionId)
            ORDER BY p.validFrom DESC
            """)
    List<UtilityPermit> findAllInScope(@Param("scope") WorkspaceScope scope, @Param("sessionId") String sessionId);

    @Query("""
            SELECT p FROM UtilityPermit p
            WHERE p.id = :id
              AND p.workspaceScope = :scope
              AND ((:sessionId IS NULL AND p.sandboxSessionId IS NULL) OR p.sandboxSessionId = :sessionId)
            """)
    Optional<UtilityPermit> findByIdInScope(@Param("id") Long id,
                                            @Param("scope") WorkspaceScope scope,
                                            @Param("sessionId") String sessionId);

    @Query(value = """
            SELECT p.* FROM utility_permits p
            WHERE p.workspace_scope = :scope
              AND ((:sessionId IS NULL AND p.sandbox_session_id IS NULL) OR p.sandbox_session_id = :sessionId)
              AND p.status = 'ACTIVE'
              AND :checkDate BETWEEN p.valid_from AND p.valid_to
              AND (
                ST_Intersects(p.geometry, ST_GeomFromText(:pointWkt, 4326))
                OR ST_Distance(p.geometry, ST_GeomFromText(:pointWkt, 4326)) <= 10.0
              )
            ORDER BY p.valid_to DESC
            """, nativeQuery = true)
    List<UtilityPermit> findActiveIntersectingPermits(@Param("scope") String scope,
                                                      @Param("sessionId") String sessionId,
                                                      @Param("pointWkt") String pointWkt,
                                                      @Param("checkDate") LocalDate checkDate);

    @Modifying
    @Query("DELETE FROM UtilityPermit p WHERE p.workspaceScope = 'SANDBOX' AND p.sandboxSessionId = :sessionId")
    void deleteBySandboxSessionId(@Param("sessionId") String sessionId);
}
