package com.recrutement.repository;

import com.recrutement.entity.Company;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CompanyRepository extends JpaRepository<Company, Long> {
    List<Company> findByArchivedFalse();
    boolean existsByIdAndArchivedFalse(Long id);
}

