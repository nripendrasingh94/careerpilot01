package com.careeragent.audit.service;

import com.careeragent.audit.dto.*;
import com.careeragent.audit.entity.AuditLog;
import com.careeragent.audit.entity.GdprDeletionRequest;
import com.careeragent.audit.repository.AuditLogRepository;
import com.careeragent.audit.repository.GdprDeletionRequestRepository;
import com.careeragent.common.exception.CareerAgentException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository auditLogRepository;
    private final GdprDeletionRequestRepository gdprRequestRepository;
    private final ObjectMapper objectMapper;

    public AuditService(AuditLogRepository auditLogRepository, 
                       GdprDeletionRequestRepository gdprRequestRepository) {
        this.auditLogRepository = auditLogRepository;
        this.gdprRequestRepository = gdprRequestRepository;
        this.objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    @Transactional
    public void logAction(CreateAuditLogRequest request) {
        AuditLog auditLog = new AuditLog();
        auditLog.setTenantId(request.getTenantId());
        auditLog.setUserId(request.getUserId());
        auditLog.setAction(request.getAction());
        auditLog.setResourceType(request.getResourceType());
        auditLog.setResourceId(request.getResourceId());
        auditLog.setActionType(request.getActionType());
        auditLog.setIpAddress(request.getIpAddress());
        auditLog.setUserAgent(request.getUserAgent());
        auditLog.setSessionId(request.getSessionId());
        auditLog.setGdprRelevant(request.getGdprRelevant());
        auditLog.setDataSubjectType(request.getDataSubjectType());
        auditLog.setSuccess(request.getSuccess());
        auditLog.setErrorMessage(request.getErrorMessage());

        try {
            if (request.getOldValues() != null) {
                auditLog.setOldValues(objectMapper.writeValueAsString(request.getOldValues()));
            }
            if (request.getNewValues() != null) {
                auditLog.setNewValues(objectMapper.writeValueAsString(request.getNewValues()));
            }
            if (request.getMetadata() != null) {
                auditLog.setMetadata(objectMapper.writeValueAsString(request.getMetadata()));
            }
        } catch (Exception e) {
            log.error("Failed to serialize audit log values", e);
        }

        auditLogRepository.save(auditLog);
        log.debug("Audit log created: {} for user: {}", request.getAction(), request.getUserId());
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> getAuditLogs(UUID tenantId, Pageable pageable) {
        return auditLogRepository.findByTenantIdOrderByTimestampDesc(tenantId, pageable)
                .map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> getUserAuditLogs(UUID userId, UUID tenantId, Pageable pageable) {
        return auditLogRepository.findByUserIdAndTenantIdOrderByTimestampDesc(userId, tenantId, pageable)
                .map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> getAuditLogsByDateRange(UUID tenantId, 
                                                          LocalDateTime startDate, 
                                                          LocalDateTime endDate, 
                                                          Pageable pageable) {
        return auditLogRepository.findByTenantIdAndDateRange(tenantId, startDate, endDate, pageable)
                .map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> getResourceHistory(UUID tenantId, String resourceType, String resourceId) {
        return auditLogRepository.findByResource(tenantId, resourceType, resourceId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> getGdprRelevantLogs(UUID tenantId, Pageable pageable) {
        return auditLogRepository.findGdprRelevantLogs(tenantId, pageable)
                .map(this::mapToResponse);
    }

    @Transactional
    public GdprDeletionRequest createDeletionRequest(CreateDeletionRequest request, UUID userId, UUID tenantId) {
        GdprDeletionRequest deletionRequest = new GdprDeletionRequest();
        deletionRequest.setTenantId(tenantId);
        deletionRequest.setUserId(userId);
        deletionRequest.setRequestType(request.getRequestType());
        deletionRequest.setReason(request.getReason());
        deletionRequest.setStatus(GdprDeletionRequest.RequestStatus.PENDING);

        deletionRequest = gdprRequestRepository.save(deletionRequest);

        // Log the deletion request
        logAction(CreateAuditLogRequest.builder()
                .tenantId(tenantId)
                .userId(userId)
                .action("GDPR_DELETION_REQUESTED")
                .resourceType("GDPR_REQUEST")
                .resourceId(deletionRequest.getId().toString())
                .actionType(AuditLog.ActionType.DELETE)
                .gdprRelevant(true)
                .dataSubjectType("USER")
                .build());

        log.info("GDPR deletion request created: {} for user: {}", deletionRequest.getId(), userId);
        return deletionRequest;
    }

    @Transactional
    public void processDeletionRequest(UUID requestId, UUID tenantId, UUID adminId) {
        GdprDeletionRequest request = gdprRequestRepository.findByIdAndTenantId(requestId, tenantId)
                .orElseThrow(() -> new CareerAgentException("Deletion request not found", HttpStatus.NOT_FOUND));

        if (request.getStatus() != GdprDeletionRequest.RequestStatus.PENDING) {
            throw new CareerAgentException("Request is not in PENDING status", HttpStatus.BAD_REQUEST);
        }

        request.setStatus(GdprDeletionRequest.RequestStatus.IN_PROGRESS);
        gdprRequestRepository.save(request);

        // Log processing start
        logAction(CreateAuditLogRequest.builder()
                .tenantId(tenantId)
                .userId(request.getUserId())
                .action("GDPR_DELETION_PROCESSING")
                .resourceType("GDPR_REQUEST")
                .resourceId(requestId.toString())
                .actionType(AuditLog.ActionType.UPDATE)
                .gdprRelevant(true)
                .build());

        log.info("Processing GDPR deletion request: {} for user: {}", requestId, request.getUserId());
    }

    @Transactional
    public void completeDeletionRequest(UUID requestId, UUID tenantId, DeletionSummary summary) {
        GdprDeletionRequest request = gdprRequestRepository.findByIdAndTenantId(requestId, tenantId)
                .orElseThrow(() -> new CareerAgentException("Deletion request not found", HttpStatus.NOT_FOUND));

        request.setStatus(GdprDeletionRequest.RequestStatus.COMPLETED);
        request.setCompletedAt(LocalDateTime.now());

        try {
            request.setDeletionSummary(objectMapper.writeValueAsString(summary));
            request.setAffectedEntities(objectMapper.writeValueAsString(summary.getAffectedEntities()));
        } catch (Exception e) {
            log.error("Failed to serialize deletion summary", e);
        }

        gdprRequestRepository.save(request);

        // Log completion
        logAction(CreateAuditLogRequest.builder()
                .tenantId(tenantId)
                .userId(request.getUserId())
                .action("GDPR_DELETION_COMPLETED")
                .resourceType("GDPR_REQUEST")
                .resourceId(requestId.toString())
                .actionType(AuditLog.ActionType.DELETE)
                .gdprRelevant(true)
                .build());

        log.info("GDPR deletion request completed: {} for user: {}", requestId, request.getUserId());
    }

    @Transactional(readOnly = true)
    public List<GdprDeletionRequest> getUserDeletionRequests(UUID userId, UUID tenantId) {
        return gdprRequestRepository.findByTenantIdAndUserIdOrderByRequestedAtDesc(tenantId, userId);
    }

    @Transactional(readOnly = true)
    public DataExportResponse exportUserData(UUID userId, UUID tenantId) {
        // Collect all audit logs for the user
        Page<AuditLog> auditLogs = auditLogRepository.findByUserIdAndTenantIdOrderByTimestampDesc(
                userId, tenantId, Pageable.unpaged());

        // Collect deletion requests
        List<GdprDeletionRequest> deletionRequests = gdprRequestRepository.findByTenantIdAndUserIdOrderByRequestedAtDesc(
                tenantId, userId);

        // Build export data
        Map<String, Object> exportData = new HashMap<>();
        exportData.put("userId", userId);
        exportData.put("tenantId", tenantId);
        exportData.put("exportedAt", LocalDateTime.now());
        exportData.put("auditLogs", auditLogs.getContent().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList()));
        exportData.put("deletionRequests", deletionRequests);

        // Log the export
        logAction(CreateAuditLogRequest.builder()
                .tenantId(tenantId)
                .userId(userId)
                .action("DATA_EXPORT_REQUESTED")
                .resourceType("USER_DATA")
                .resourceId(userId.toString())
                .actionType(AuditLog.ActionType.EXPORT)
                .gdprRelevant(true)
                .build());

        return DataExportResponse.builder()
                .userId(userId)
                .exportedAt(LocalDateTime.now())
                .data(exportData)
                .build();
    }

    @Transactional(readOnly = true)
    public AuditStatsResponse getAuditStats(UUID tenantId) {
        LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);

        long totalLogs = auditLogRepository.countByUserSince(tenantId, null, thirtyDaysAgo);
        List<Object[]> actionCounts = auditLogRepository.countActionsByType(tenantId, thirtyDaysAgo);

        Map<String, Long> actionStats = actionCounts.stream()
                .collect(Collectors.toMap(
                        row -> (String) row[0],
                        row -> (Long) row[1]
                ));

        return AuditStatsResponse.builder()
                .totalLogsLast30Days(totalLogs)
                .actionCounts(actionStats)
                .build();
    }

    private AuditLogResponse mapToResponse(AuditLog auditLog) {
        Map<String, Object> oldValues = null;
        Map<String, Object> newValues = null;
        Map<String, Object> metadata = null;

        try {
            if (auditLog.getOldValues() != null) {
                oldValues = objectMapper.readValue(auditLog.getOldValues(), Map.class);
            }
            if (auditLog.getNewValues() != null) {
                newValues = objectMapper.readValue(auditLog.getNewValues(), Map.class);
            }
            if (auditLog.getMetadata() != null) {
                metadata = objectMapper.readValue(auditLog.getMetadata(), Map.class);
            }
        } catch (Exception e) {
            log.error("Failed to deserialize audit log values", e);
        }

        return AuditLogResponse.builder()
                .id(auditLog.getId())
                .userId(auditLog.getUserId())
                .action(auditLog.getAction())
                .resourceType(auditLog.getResourceType())
                .resourceId(auditLog.getResourceId())
                .actionType(auditLog.getActionType())
                .oldValues(oldValues)
                .newValues(newValues)
                .ipAddress(auditLog.getIpAddress())
                .userAgent(auditLog.getUserAgent())
                .metadata(metadata)
                .timestamp(auditLog.getTimestamp())
                .success(auditLog.getSuccess())
                .gdprRelevant(auditLog.getGdprRelevant())
                .build();
    }
}
