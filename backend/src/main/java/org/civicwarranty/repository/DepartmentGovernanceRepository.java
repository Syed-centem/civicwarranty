package org.civicwarranty.repository;

import org.civicwarranty.domain.DepartmentGovernance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DepartmentGovernanceRepository extends JpaRepository<DepartmentGovernance, Long> {
    Optional<DepartmentGovernance> findByDepartmentCode(String departmentCode);
}
