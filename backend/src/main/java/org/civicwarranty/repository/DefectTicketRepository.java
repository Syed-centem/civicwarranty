package org.civicwarranty.repository;

import org.civicwarranty.domain.DefectTicket;
import org.civicwarranty.domain.WorkspaceScope;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DefectTicketRepository extends JpaRepository<DefectTicket, Long> {

    @Query("""
            SELECT t FROM DefectTicket t
            WHERE t.workspaceScope = :scope
              AND ((:sessionId IS NULL AND t.sandboxSessionId IS NULL) OR t.sandboxSessionId = :sessionId)
            ORDER BY t.createdAt DESC
            """)
    List<DefectTicket> findAllInScope(@Param("scope") WorkspaceScope scope, @Param("sessionId") String sessionId);

    @Query("""
            SELECT t FROM DefectTicket t
            WHERE t.assetId = :assetId
              AND t.workspaceScope = :scope
              AND ((:sessionId IS NULL AND t.sandboxSessionId IS NULL) OR t.sandboxSessionId = :sessionId)
            ORDER BY t.createdAt DESC
            """)
    List<DefectTicket> findByAssetInScope(@Param("assetId") Long assetId,
                                          @Param("scope") WorkspaceScope scope,
                                          @Param("sessionId") String sessionId);

    @Query("""
            SELECT t FROM DefectTicket t
            WHERE t.id = :id
              AND t.workspaceScope = :scope
              AND ((:sessionId IS NULL AND t.sandboxSessionId IS NULL) OR t.sandboxSessionId = :sessionId)
            """)
    Optional<DefectTicket> findByIdInScope(@Param("id") Long id,
                                           @Param("scope") WorkspaceScope scope,
                                           @Param("sessionId") String sessionId);

    @Query(value = """
            SELECT t.* FROM defect_tickets t
            WHERE t.workspace_scope = :scope
              AND ((:sessionId IS NULL AND t.sandbox_session_id IS NULL) OR t.sandbox_session_id = :sessionId)
              AND t.asset_id = :assetId
              AND t.state NOT IN ('VERIFIED_RELEASE', 'ESCALATED_PENALTY')
              AND ST_Distance_Sphere(t.location, ST_GeomFromText(:pointWkt, 4326)) <= :radiusMeters
            ORDER BY ST_Distance_Sphere(t.location, ST_GeomFromText(:pointWkt, 4326)) ASC
            LIMIT 1
            """, nativeQuery = true)
    Optional<DefectTicket> findNearbyParentTicket(@Param("scope") String scope,
                                                  @Param("sessionId") String sessionId,
                                                  @Param("assetId") Long assetId,
                                                  @Param("pointWkt") String pointWkt,
                                                  @Param("radiusMeters") double radiusMeters);

    @Query(value = """
            SELECT ST_Distance_Sphere(t.location, ST_GeomFromText(:repairPointWkt, 4326))
            FROM defect_tickets t
            WHERE t.id = :ticketId
              AND t.workspace_scope = :scope
              AND ((:sessionId IS NULL AND t.sandbox_session_id IS NULL) OR t.sandbox_session_id = :sessionId)
            """, nativeQuery = true)
    Double computeRepairDistanceMeters(@Param("ticketId") Long ticketId,
                                       @Param("scope") String scope,
                                       @Param("sessionId") String sessionId,
                                       @Param("repairPointWkt") String repairPointWkt);

    @Query(value = """
            SELECT COUNT(*) FROM defect_tickets t
            WHERE t.asset_id = :assetId
              AND t.workspace_scope = :scope
              AND ((:sessionId IS NULL AND t.sandbox_session_id IS NULL) OR t.sandbox_session_id = :sessionId)
              AND t.state IN ('FREEZE_ACTIVE', 'NOTICE_ISSUED', 'JOINT_INSPECTION_LOGGED', 'REPAIR_SUBMITTED')
            """, nativeQuery = true)
    long countActiveBlockingTickets(@Param("assetId") Long assetId,
                                    @Param("scope") String scope,
                                    @Param("sessionId") String sessionId);

    @Modifying
    @Query("DELETE FROM DefectTicket t WHERE t.workspaceScope = 'SANDBOX' AND t.sandboxSessionId = :sessionId")
    void deleteBySandboxSessionId(@Param("sessionId") String sessionId);
}
