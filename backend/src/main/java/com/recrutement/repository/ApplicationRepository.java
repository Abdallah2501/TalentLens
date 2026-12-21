package com.recrutement.repository;

import com.recrutement.entity.Application;
import com.recrutement.entity.ApplicationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ApplicationRepository extends JpaRepository<Application, Long> {

    List<Application> findByCandidateIdOrderByAppliedAtDesc(Long candidateId);

    List<Application> findByJobOfferId(Long jobOfferId);

    @Query(value = "select a from Application a where a.jobOffer.id = :jobId and (:minScore is null or a.matchScore >= :minScore) order by case when a.matchScore is null then 1 else 0 end, a.matchScore desc",
           countQuery = "select count(a) from Application a where a.jobOffer.id = :jobId and (:minScore is null or a.matchScore >= :minScore)")
    Page<Application> findPageForJob(@Param("jobId") Long jobId, @Param("minScore") Double minScore, Pageable pageable);

    List<Application> findByJobOfferRecruiterId(Long recruiterId);

    boolean existsByJobOfferIdAndCandidateId(Long jobOfferId, Long candidateId);

    long countByJobOfferId(Long jobOfferId);

    long countByJobOfferRecruiterIdAndStatus(Long recruiterId, ApplicationStatus status);

    @Query("select a from Application a join fetch a.jobOffer where a.id = :id")
    Optional<Application> findWithJobById(@Param("id") Long id);
}
