package com.recrutement.repository;

import com.recrutement.entity.Competency;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CompetencyRepository extends JpaRepository<Competency, Long> {
    Optional<Competency> findByNameIgnoreCase(String name);
    List<Competency> findByNameIgnoreCaseIn(Collection<String> names);
}
