package org.civicwarranty.repository;

import org.civicwarranty.domain.ContractTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ContractTemplateRepository extends JpaRepository<ContractTemplate, Long> {
    Optional<ContractTemplate> findByCode(String code);
}
