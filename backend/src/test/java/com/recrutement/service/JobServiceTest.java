package com.recrutement.service;

import com.recrutement.dto.Dtos.JobDto;
import com.recrutement.entity.JobOffer;
import com.recrutement.entity.JobStatus;
import com.recrutement.entity.Role;
import com.recrutement.entity.User;
import com.recrutement.repository.ApplicationRepository;
import com.recrutement.repository.JobOfferRepository;
import com.recrutement.repository.CompanyRepository;
import com.recrutement.entity.Company;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobServiceTest {
    @Mock JobOfferRepository jobs;
    @Mock ApplicationRepository applications;
    @Mock Mappers mappers;
    @Mock CompetencyService competencyService;
    @Mock CompanyRepository companies;
    JobService service;
    User recruiter;
    JobOffer job;

    @BeforeEach void setUp() {
        service = new JobService(jobs, applications, mappers, competencyService, companies);
        recruiter = new User(); recruiter.setId(7L); recruiter.setRole(Role.RECRUITER);
        job = new JobOffer(); job.setId(9L); job.setRecruiter(recruiter); job.setStatus(JobStatus.DRAFT);
        Company company = new Company(); company.setId(1L); recruiter.setCompany(company); job.setCompany(company);
        when(jobs.findById(9L)).thenReturn(Optional.of(job));
        when(applications.countByJobOfferId(9L)).thenReturn(0L);
    }

    @Test void transitionsDraftToPublishedToClosed() {
        when(mappers.toJobDto(job, 0L)).thenReturn(null);
        service.publish(recruiter, 9L);
        assertEquals(JobStatus.PUBLISHED, job.getStatus());
        service.close(recruiter, 9L);
        assertEquals(JobStatus.CLOSED, job.getStatus());
    }
}
