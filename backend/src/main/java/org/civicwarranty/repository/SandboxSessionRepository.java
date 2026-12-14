package org.civicwarranty.repository;

import org.civicwarranty.domain.SandboxSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface SandboxSessionRepository extends JpaRepository<SandboxSession, String> {
    List<SandboxSession> findByExpiresAtBefore(Instant cutoff);
}
