package org.civicwarranty.repository;

import org.civicwarranty.domain.Asset;
import org.civicwarranty.domain.WorkspaceScope;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AssetRepository extends JpaRepository<Asset, Long> {

    @Query("""
            SELECT a FROM Asset a
            WHERE a.workspaceScope = :scope
              AND ((:sessionId IS NULL AND a.sandboxSessionId IS NULL) OR a.sandboxSessionId = :sessionId)
            ORDER BY a.createdAt DESC
            """)
    List<Asset> findAllInScope(@Param("scope") WorkspaceScope scope, @Param("sessionId") String sessionId);

    @Query("""
            SELECT a FROM Asset a
            WHERE a.id = :id
              AND a.workspaceScope = :scope
              AND ((:sessionId IS NULL AND a.sandboxSessionId IS NULL) OR a.sandboxSessionId = :sessionId)
            """)
    Optional<Asset> findByIdInScope(@Param("id") Long id,
                                    @Param("scope") WorkspaceScope scope,
                                    @Param("sessionId") String sessionId);

    @Query("""
            SELECT a FROM Asset a
            WHERE a.assetCode = :assetCode
              AND a.workspaceScope = :scope
              AND ((:sessionId IS NULL AND a.sandboxSessionId IS NULL) OR a.sandboxSessionId = :sessionId)
            """)
    Optional<Asset> findByAssetCodeInScope(@Param("assetCode") String assetCode,
                                           @Param("scope") WorkspaceScope scope,
                                           @Param("sessionId") String sessionId);

    @Query(value = """
            SELECT a.* FROM assets a
            WHERE a.workspace_scope = :scope
              AND ((:sessionId IS NULL AND a.sandbox_session_id IS NULL) OR a.sandbox_session_id = :sessionId)
              AND (
                ST_Intersects(a.geometry, ST_GeomFromText(:pointWkt, 4326))
                OR ST_Distance(a.geometry, ST_GeomFromText(:pointWkt, 4326)) <= :radiusMeters
              )
            ORDER BY ST_Distance(a.geometry, ST_GeomFromText(:pointWkt, 4326)) ASC
            LIMIT 10
            """, nativeQuery = true)
    List<Asset> findNearbyInScope(@Param("scope") String scope,
                                  @Param("sessionId") String sessionId,
                                  @Param("pointWkt") String pointWkt,
                                  @Param("radiusMeters") double radiusMeters);

    @Query(value = """
            SELECT a.* FROM assets a
            WHERE a.workspace_scope = :scope
              AND ((:sessionId IS NULL AND a.sandbox_session_id IS NULL) OR a.sandbox_session_id = :sessionId)
              AND a.workmanship_dlp_expiry >= :today
              AND ST_Intersects(a.geometry, ST_GeomFromText(:geomWkt, 4326))
            """, nativeQuery = true)
    List<Asset> findIntersectingActiveDlpAssets(@Param("scope") String scope,
                                                @Param("sessionId") String sessionId,
                                                @Param("geomWkt") String geomWkt,
                                                @Param("today") LocalDate today);

    List<Asset> findByWorkspaceScopeAndWorkmanshipDlpExpiryBetween(WorkspaceScope scope, LocalDate start, LocalDate end);

    @Modifying
    @Query("DELETE FROM Asset a WHERE a.workspaceScope = 'SANDBOX' AND a.sandboxSessionId = :sessionId")
    void deleteBySandboxSessionId(@Param("sessionId") String sessionId);
}
