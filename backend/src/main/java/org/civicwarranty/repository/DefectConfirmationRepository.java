package org.civicwarranty.repository;

import org.civicwarranty.domain.DefectConfirmation;
import org.civicwarranty.domain.WorkspaceScope;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface DefectConfirmationRepository extends JpaRepository<DefectConfirmation, Long> {

    @Query("""
            SELECT c FROM DefectConfirmation c
            WHERE c.ticketId = :ticketId
              AND c.workspaceScope = :scope
              AND ((:sessionId IS NULL AND c.sandboxSessionId IS NULL) OR c.sandboxSessionId = :sessionId)
            ORDER BY c.createdAt ASC
            """)
    List<DefectConfirmation> findByTicketInScope(@Param("ticketId") Long ticketId,
                                                 @Param("scope") WorkspaceScope scope,
                                                 @Param("sessionId") String sessionId);

    @Modifying
    @Query("DELETE FROM DefectConfirmation c WHERE c.workspaceScope = 'SANDBOX' AND c.sandboxSessionId = :sessionId")
    void deleteBySandboxSessionId(@Param("sessionId") String sessionId);
}
