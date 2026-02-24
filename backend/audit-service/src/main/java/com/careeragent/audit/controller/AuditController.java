package com.careeragent.audit.controller;

import com.careeragent.audit.dto.*;
import com.careeragent.audit.entity.GdprDeletionRequest;
import com.careeragent.audit.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/audit")
@RequiredArgsConstructor
public class AuditController {

    private final AuditService auditService;

    @PostMapping("/logs")
    public ResponseEntity<Void> createAuditLog(@RequestBody CreateAuditLogRequest request) {
        auditService.logAction(request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @GetMapping("/logs")
    public ResponseEntity<Page<AuditLogResponse>> getAuditLogs(
            @RequestAttribute("tenantId") UUID tenantId,
            Pageable pageable) {
        Page<AuditLogResponse> logs = auditService.getAuditLogs(tenantId, pageable);
        return ResponseEntity.ok(logs);
    }

    @GetMapping("/logs/user/{userId}")
    public ResponseEntity<Page<AuditLogResponse>> getUserAuditLogs(
            @PathVariable UUID userId,
            @RequestAttribute("tenantId") UUID tenantId,
            Pageable pageable) {
        Page<AuditLogResponse> logs = auditService.getUserAuditLogs(userId, tenantId, pageable);
        return ResponseEntity.ok(logs);
    }

    @GetMapping("/logs/range")
    public ResponseEntity<Page<AuditLogResponse>> getAuditLogsByDateRange(
            @RequestAttribute("tenantId") UUID tenantId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            Pageable pageable) {
        Page<AuditLogResponse> logs = auditService.getAuditLogsByDateRange(tenantId, startDate, endDate, pageable);
        return ResponseEntity.ok(logs);
    }

    @GetMapping("/logs/resource/{resourceType}/{resourceId}")
    public ResponseEntity<List<AuditLogResponse>> getResourceHistory(
            @RequestAttribute("tenantId") UUID tenantId,
            @PathVariable String resourceType,
            @PathVariable String resourceId) {
        List<AuditLogResponse> logs = auditService.getResourceHistory(tenantId, resourceType, resourceId);
        return ResponseEntity.ok(logs);
    }

    @GetMapping("/logs/gdpr")
    public ResponseEntity<Page<AuditLogResponse>> getGdprRelevantLogs(
            @RequestAttribute("tenantId") UUID tenantId,
            Pageable pageable) {
        Page<AuditLogResponse> logs = auditService.getGdprRelevantLogs(tenantId, pageable);
        return ResponseEntity.ok(logs);
    }

    @PostMapping("/gdpr/deletion-request")
    public ResponseEntity<GdprDeletionRequest> createDeletionRequest(
            @RequestBody CreateDeletionRequest request,
            @RequestAttribute("userId") UUID userId,
            @RequestAttribute("tenantId") UUID tenantId) {
        GdprDeletionRequest deletionRequest = auditService.createDeletionRequest(request, userId, tenantId);
        return ResponseEntity.status(HttpStatus.CREATED).body(deletionRequest);
    }

    @PostMapping("/gdpr/deletion-request/{requestId}/process")
    public ResponseEntity<Void> processDeletionRequest(
            @PathVariable UUID requestId,
            @RequestAttribute("tenantId") UUID tenantId,
            @RequestAttribute("userId") UUID adminId) {
        auditService.processDeletionRequest(requestId, tenantId, adminId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/gdpr/deletion-request/{requestId}/complete")
    public ResponseEntity<Void> completeDeletionRequest(
            @PathVariable UUID requestId,
            @RequestAttribute("tenantId") UUID tenantId,
            @RequestBody DeletionSummary summary) {
        auditService.completeDeletionRequest(requestId, tenantId, summary);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/gdpr/deletion-requests")
    public ResponseEntity<List<GdprDeletionRequest>> getUserDeletionRequests(
            @RequestAttribute("userId") UUID userId,
            @RequestAttribute("tenantId") UUID tenantId) {
        List<GdprDeletionRequest> requests = auditService.getUserDeletionRequests(userId, tenantId);
        return ResponseEntity.ok(requests);
    }

    @GetMapping("/gdpr/export")
    public ResponseEntity<DataExportResponse> exportUserData(
            @RequestAttribute("userId") UUID userId,
            @RequestAttribute("tenantId") UUID tenantId) {
        DataExportResponse export = auditService.exportUserData(userId, tenantId);
        return ResponseEntity.ok(export);
    }

    @GetMapping("/stats")
    public ResponseEntity<AuditStatsResponse> getAuditStats(
            @RequestAttribute("tenantId") UUID tenantId) {
        AuditStatsResponse stats = auditService.getAuditStats(tenantId);
        return ResponseEntity.ok(stats);
    }
}
