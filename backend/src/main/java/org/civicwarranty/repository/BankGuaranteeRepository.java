package org.civicwarranty.repository;

import org.civicwarranty.domain.BankGuarantee;
import org.civicwarranty.domain.WorkspaceScope;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface BankGuaranteeRepository extends JpaRepository<BankGuarantee, Long> {

    @Query("""
            SELECT b FROM BankGuarantee b
            WHERE b.assetId = :assetId
              AND b.workspaceScope = :scope
              AND ((:sessionId IS NULL AND b.sandboxSessionId IS NULL) OR b.sandboxSessionId = :sessionId)
            ORDER BY b.expiryDate ASC
            """)
    List<BankGuarantee> findByAssetInScope(@Param("assetId") Long assetId,
                                           @Param("scope") WorkspaceScope scope,
                                           @Param("sessionId") String sessionId);

    List<BankGuarantee> findByWorkspaceScopeAndStatusAndExpiryDateBetween(
            WorkspaceScope scope, String status, LocalDate start, LocalDate end);

    @Modifying
    @Query("DELETE FROM BankGuarantee b WHERE b.workspaceScope = 'SANDBOX' AND b.sandboxSessionId = :sessionId")
    void deleteBySandboxSessionId(@Param("sessionId") String sessionId);
}
