package com.recrutement.repository;

import com.recrutement.entity.CompanyDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CompanyDocumentRepository extends JpaRepository<CompanyDocument, Long> {
    List<CompanyDocument> findByCompanyIdOrderByImportedAtDesc(Long companyId);
    long countByCompanyId(Long companyId);
    boolean existsByCompanyIdAndSha256(Long companyId, String sha256);
}

