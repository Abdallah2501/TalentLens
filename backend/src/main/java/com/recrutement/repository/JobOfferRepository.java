package com.recrutement.repository;

import com.recrutement.entity.JobOffer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface JobOfferRepository extends JpaRepository<JobOffer, Long> {

    List<JobOffer> findByRecruiterIdOrderByCreatedAtDesc(Long recruiterId);
    List<JobOffer> findByCompanyIdOrderByCreatedAtDesc(Long companyId);
    List<JobOffer> findByCompanyIdAndStatusOrderByPublishedAtDesc(Long companyId, com.recrutement.entity.JobStatus status);
    List<JobOffer> findByCompanyIsNull();

    @Query(value = """
            select j from JobOffer j
            where j.status = com.recrutement.entity.JobStatus.PUBLISHED
              and (lower(j.title) like concat('%', :q, '%') or lower(j.description) like concat('%', :q, '%'))
              and lower(coalesce(j.location, '')) like concat('%', :location, '%')
              and (:contractType = '' or lower(coalesce(j.contractType, '')) = :contractType)
              and (:maxExperience is null or j.minExperienceYears <= :maxExperience)
              and (:skill = '' or exists (
                    select matchedSkill from JobOffer scopedJob join scopedJob.requiredCompetencies matchedSkill
                    where scopedJob = j and lower(matchedSkill.name) like concat('%', :skill, '%')
              ))
            order by j.publishedAt desc
            """,
            countQuery = """
            select count(j) from JobOffer j
            where j.status = com.recrutement.entity.JobStatus.PUBLISHED
              and (lower(j.title) like concat('%', :q, '%') or lower(j.description) like concat('%', :q, '%'))
              and lower(coalesce(j.location, '')) like concat('%', :location, '%')
              and (:contractType = '' or lower(coalesce(j.contractType, '')) = :contractType)
              and (:maxExperience is null or j.minExperienceYears <= :maxExperience)
              and (:skill = '' or exists (
                    select matchedSkill from JobOffer scopedJob join scopedJob.requiredCompetencies matchedSkill
                    where scopedJob = j and lower(matchedSkill.name) like concat('%', :skill, '%')
              ))
            """)
    Page<JobOffer> searchPublished(@Param("q") String q,
                                   @Param("location") String location,
                                   @Param("contractType") String contractType,
                                   @Param("maxExperience") Double maxExperience,
                                   @Param("skill") String skill,
                                   Pageable pageable);
}
