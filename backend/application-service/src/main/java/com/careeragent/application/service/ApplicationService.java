package com.careeragent.application.service;

import com.careeragent.application.dto.*;
import com.careeragent.application.entity.Application;
import com.careeragent.application.entity.ApplicationStatusHistory;
import com.careeragent.application.repository.ApplicationRepository;
import com.careeragent.application.repository.ApplicationStatusHistoryRepository;
import com.careeragent.common.exception.CareerAgentException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final ApplicationStatusHistoryRepository historyRepository;

    @Transactional
    public ApplicationResponse createApplication(CreateApplicationRequest request, UUID userId, UUID tenantId) {
        // Check for duplicates
        if (request.getExternalJobId() != null && 
            applicationRepository.existsByUserIdAndTenantIdAndExternalJobIdAndDeletedFalse(
                userId, tenantId, request.getExternalJobId())) {
            throw new CareerAgentException("Already applied to this job", HttpStatus.CONFLICT);
        }

        if (request.getJobUrl() != null && 
            applicationRepository.existsByUserIdAndTenantIdAndJobUrlAndDeletedFalse(
                userId, tenantId, request.getJobUrl())) {
            throw new CareerAgentException("Already applied to this job", HttpStatus.CONFLICT);
        }

        Application application = new Application();
        application.setTenantId(tenantId);
        application.setUserId(userId);
        application.setResumeId(request.getResumeId());
        application.setJobId(request.getJobId());
        application.setExternalJobId(request.getExternalJobId());
        application.setJobTitle(request.getJobTitle());
        application.setCompany(request.getCompany());
        application.setLocation(request.getLocation());
        application.setJobUrl(request.getJobUrl());
        application.setPlatform(request.getPlatform());
        application.setMatchScore(request.getMatchScore());
        application.setSource(request.getSource());
        application.setNotes(request.getNotes());
        application.setAppliedAt(LocalDateTime.now());

        if (request.getMetadata() != null) {
            Application.ApplicationMetadata metadata = new Application.ApplicationMetadata();
            metadata.setJobDescription(request.getMetadata().getJobDescription());
            metadata.setSalaryRange(request.getMetadata().getSalaryRange());
            metadata.setEmploymentType(request.getMetadata().getEmploymentType());
            metadata.setRemote(request.getMetadata().getRemote());
            metadata.setSkills(request.getMetadata().getSkills());
            application.setMetadata(metadata);
        }

        application = applicationRepository.save(application);

        log.info("Application created: {} for user: {}", application.getId(), userId);
        return mapToResponse(application);
    }

    @Transactional(readOnly = true)
    public ApplicationResponse getApplication(UUID applicationId, UUID tenantId) {
        Application application = applicationRepository.findByIdAndTenantId(applicationId, tenantId)
                .orElseThrow(() -> new CareerAgentException("Application not found", HttpStatus.NOT_FOUND));
        return mapToResponse(application);
    }

    @Transactional(readOnly = true)
    public Page<ApplicationResponse> getUserApplications(UUID userId, UUID tenantId, Pageable pageable) {
        return applicationRepository.findByUserIdAndTenantIdAndDeletedFalse(userId, tenantId, pageable)
                .map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public Page<ApplicationResponse> getApplicationsByStatus(
            UUID userId, UUID tenantId, Application.ApplicationStatus status, Pageable pageable) {
        return applicationRepository.findByUserIdAndTenantIdAndStatusAndDeletedFalse(
                userId, tenantId, status, pageable)
                .map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public Page<ApplicationResponse> searchApplications(
            UUID userId, UUID tenantId, String query, Pageable pageable) {
        return applicationRepository.searchApplications(userId, tenantId, query, pageable)
                .map(this::mapToResponse);
    }

    @Transactional
    public ApplicationResponse updateStatus(UUID applicationId, UUID tenantId, 
                                           UpdateStatusRequest request) {
        Application application = applicationRepository.findByIdAndTenantId(applicationId, tenantId)
                .orElseThrow(() -> new CareerAgentException("Application not found", HttpStatus.NOT_FOUND));

        Application.ApplicationStatus oldStatus = application.getStatus();
        Application.ApplicationStatus newStatus = request.getNewStatus();

        application.addStatusHistory(newStatus, request.getNotes());
        
        if (request.getNotes() != null) {
            application.setNotes(request.getNotes());
        }

        application = applicationRepository.save(application);

        log.info("Application {} status updated: {} -> {}", 
                applicationId, oldStatus, newStatus);

        return mapToResponse(application);
    }

    @Transactional
    public ApplicationResponse updateApplication(UUID applicationId, UUID tenantId,
                                                UpdateApplicationRequest request) {
        Application application = applicationRepository.findByIdAndTenantId(applicationId, tenantId)
                .orElseThrow(() -> new CareerAgentException("Application not found", HttpStatus.NOT_FOUND));

        if (request.getNotes() != null) {
            application.setNotes(request.getNotes());
        }
        if (request.getFollowUpDate() != null) {
            application.setFollowUpDate(request.getFollowUpDate());
        }
        if (request.getArchived() != null) {
            application.setArchived(request.getArchived());
        }

        application = applicationRepository.save(application);
        return mapToResponse(application);
    }

    @Transactional
    public void deleteApplication(UUID applicationId, UUID tenantId) {
        Application application = applicationRepository.findByIdAndTenantId(applicationId, tenantId)
                .orElseThrow(() -> new CareerAgentException("Application not found", HttpStatus.NOT_FOUND));

        application.setDeleted(true);
        application.setDeletedAt(LocalDateTime.now());
        applicationRepository.save(application);

        log.info("Application deleted: {}", applicationId);
    }

    @Transactional(readOnly = true)
    public DailyStatsResponse getDailyStats(UUID userId, UUID tenantId) {
        LocalDate today = LocalDate.now();
        LocalDateTime startOfDay = today.atStartOfDay();
        LocalDateTime endOfDay = today.atTime(LocalTime.MAX);

        long totalToday = applicationRepository.countByUserIdAndTenantIdAndAppliedAtBetween(
                userId, tenantId, startOfDay, endOfDay);

        long linkedInToday = applicationRepository.countByUserIdAndTenantIdAndPlatformAndAppliedAtBetween(
                userId, tenantId, "linkedin", startOfDay, endOfDay);

        long naukriToday = applicationRepository.countByUserIdAndTenantIdAndPlatformAndAppliedAtBetween(
                userId, tenantId, "naukri", startOfDay, endOfDay);

        return DailyStatsResponse.builder()
                .totalToday(totalToday)
                .linkedInToday(linkedInToday)
                .naukriToday(naukriToday)
                .dailyLimit(20)
                .remainingToday(Math.max(0, 20 - totalToday))
                .build();
    }

    @Transactional(readOnly = true)
    public ApplicationStatsResponse getApplicationStats(UUID userId, UUID tenantId) {
        List<Object[]> statusCounts = applicationRepository.countByStatus(userId, tenantId);
        List<Object[]> platformCounts = applicationRepository.countByPlatform(userId, tenantId);

        Map<String, Long> statusStats = statusCounts.stream()
                .collect(Collectors.toMap(
                        row -> ((Application.ApplicationStatus) row[0]).name(),
                        row -> (Long) row[1]
                ));

        Map<String, Long> platformStats = platformCounts.stream()
                .collect(Collectors.toMap(
                        row -> (String) row[0],
                        row -> (Long) row[1]
                ));

        return ApplicationStatsResponse.builder()
                .statusCounts(statusStats)
                .platformCounts(platformStats)
                .build();
    }

    @Transactional(readOnly = true)
    public boolean checkIfApplied(UUID userId, UUID tenantId, String externalJobId) {
        if (externalJobId == null) return false;
        return applicationRepository.existsByUserIdAndTenantIdAndExternalJobIdAndDeletedFalse(
                userId, tenantId, externalJobId);
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> getFollowUps(UUID userId, UUID tenantId, LocalDate date) {
        return applicationRepository.findByUserIdAndTenantIdAndFollowUpDateAndDeletedFalse(
                userId, tenantId, date)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    private ApplicationResponse mapToResponse(Application application) {
        return ApplicationResponse.builder()
                .id(application.getId())
                .userId(application.getUserId())
                .jobId(application.getJobId())
                .externalJobId(application.getExternalJobId())
                .jobTitle(application.getJobTitle())
                .company(application.getCompany())
                .location(application.getLocation())
                .jobUrl(application.getJobUrl())
                .platform(application.getPlatform())
                .status(application.getStatus())
                .matchScore(application.getMatchScore())
                .appliedAt(application.getAppliedAt())
                .source(application.getSource())
                .notes(application.getNotes())
                .followUpDate(application.getFollowUpDate())
                .archived(application.getArchived())
                .createdAt(application.getCreatedAt())
                .updatedAt(application.getUpdatedAt())
                .build();
    }
}
