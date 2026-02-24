package com.careeragent.matching.service;

import com.careeragent.common.exception.CareerAgentException;
import com.careeragent.matching.dto.CreateJobRequest;
import com.careeragent.matching.entity.Job;
import com.careeragent.matching.repository.JobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobManagementService {

    private final JobRepository jobRepository;

    @Transactional
    public Job createJob(CreateJobRequest request, UUID userId, UUID tenantId) {
        Job job = new Job();
        job.setTenantId(tenantId);
        job.setUserId(userId);
        job.setExternalId(request.getExternalId());
        job.setTitle(request.getTitle());
        job.setCompany(request.getCompany());
        job.setDescription(request.getDescription());
        job.setLocation(request.getLocation());
        job.setRemoteType(request.getRemoteType() != null ? request.getRemoteType() : Job.RemoteType.UNKNOWN);
        job.setEmploymentType(request.getEmploymentType() != null ? request.getEmploymentType() : Job.EmploymentType.FULL_TIME);
        job.setSalaryMin(request.getSalaryMin());
        job.setSalaryMax(request.getSalaryMax());
        job.setSalaryCurrency(request.getSalaryCurrency() != null ? request.getSalaryCurrency() : "USD");
        job.setSalaryPeriod(request.getSalaryPeriod() != null ? request.getSalaryPeriod() : Job.SalaryPeriod.YEARLY);
        job.setUrl(request.getUrl());
        job.setSource(request.getSource());
        job.setPostedDate(request.getPostedDate() != null ? request.getPostedDate() : LocalDate.now());
        job.setRequirements(request.getRequirements());
        job.setActive(true);
        job.setApplied(false);

        Job saved = jobRepository.save(job);
        log.info("Job created: {} for user: {}", saved.getId(), userId);
        return saved;
    }

    @Transactional(readOnly = true)
    public Page<Job> getUserJobs(UUID userId, UUID tenantId, Pageable pageable) {
        return jobRepository.findByUserIdAndTenantIdAndActiveTrueAndDeletedFalse(userId, tenantId, pageable);
    }

    @Transactional(readOnly = true)
    public Job getJob(UUID jobId, UUID tenantId) {
        return jobRepository.findById(jobId)
                .filter(job -> job.getTenantId().equals(tenantId))
                .orElseThrow(() -> new CareerAgentException("Job not found", HttpStatus.NOT_FOUND));
    }

    @Transactional
    public void markJobAsApplied(UUID jobId, UUID tenantId) {
        Job job = getJob(jobId, tenantId);
        job.setApplied(true);
        jobRepository.save(job);
        log.info("Job marked as applied: {}", jobId);
    }

    @Transactional
    public void deleteJob(UUID jobId, UUID tenantId) {
        Job job = getJob(jobId, tenantId);
        job.setDeleted(true);
        jobRepository.save(job);
        log.info("Job deleted: {}", jobId);
    }

    @Transactional(readOnly = true)
    public List<Job> getActiveUnappliedJobs(UUID userId, UUID tenantId) {
        return jobRepository.findByUserIdAndTenantIdAndActiveTrueAndAppliedFalseAndDeletedFalse(userId, tenantId);
    }

    @Transactional(readOnly = true)
    public Page<Job> searchJobs(UUID tenantId, String query, Pageable pageable) {
        return jobRepository.searchJobs(tenantId, query, pageable);
    }
}
