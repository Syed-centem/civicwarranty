package org.civicwarranty.repository;

import org.civicwarranty.domain.DscSignature;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DscSignatureRepository extends JpaRepository<DscSignature, Long> {
    @Modifying
    @Query("DELETE FROM DscSignature d WHERE d.workspaceScope = 'SANDBOX' AND d.sandboxSessionId = :sessionId")
    void deleteBySandboxSessionId(@Param("sessionId") String sessionId);
}
