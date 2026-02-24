package com.careeragent.application.controller;

import com.careeragent.application.dto.*;
import com.careeragent.application.entity.Application;
import com.careeragent.application.service.ApplicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/applications")
@RequiredArgsConstructor
public class ApplicationController {

    private final ApplicationService applicationService;

    @PostMapping
    public ResponseEntity<ApplicationResponse> createApplication(
            @Valid @RequestBody CreateApplicationRequest request,
            @RequestAttribute("userId") UUID userId,
            @RequestAttribute("tenantId") UUID tenantId) {
        
        ApplicationResponse response = applicationService.createApplication(request, userId, tenantId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<Page<ApplicationResponse>> getApplications(
            @RequestAttribute("userId") UUID userId,
            @RequestAttribute("tenantId") UUID tenantId,
            Pageable pageable) {
        
        Page<ApplicationResponse> applications = applicationService.getUserApplications(userId, tenantId, pageable);
        return ResponseEntity.ok(applications);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApplicationResponse> getApplication(
            @PathVariable UUID id,
            @RequestAttribute("tenantId") UUID tenantId) {
        
        ApplicationResponse application = applicationService.getApplication(id, tenantId);
        return ResponseEntity.ok(application);
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<Page<ApplicationResponse>> getApplicationsByStatus(
            @PathVariable Application.ApplicationStatus status,
            @RequestAttribute("userId") UUID userId,
            @RequestAttribute("tenantId") UUID tenantId,
            Pageable pageable) {
        
        Page<ApplicationResponse> applications = applicationService.getApplicationsByStatus(
                userId, tenantId, status, pageable);
        return ResponseEntity.ok(applications);
    }

    @GetMapping("/search")
    public ResponseEntity<Page<ApplicationResponse>> searchApplications(
            @RequestParam String query,
            @RequestAttribute("userId") UUID userId,
            @RequestAttribute("tenantId") UUID tenantId,
            Pageable pageable) {
        
        Page<ApplicationResponse> applications = applicationService.searchApplications(
                userId, tenantId, query, pageable);
        return ResponseEntity.ok(applications);
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<ApplicationResponse> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateStatusRequest request,
            @RequestAttribute("tenantId") UUID tenantId) {
        
        ApplicationResponse application = applicationService.updateStatus(id, tenantId, request);
        return ResponseEntity.ok(application);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApplicationResponse> updateApplication(
            @PathVariable UUID id,
            @RequestBody UpdateApplicationRequest request,
            @RequestAttribute("tenantId") UUID tenantId) {
        
        ApplicationResponse application = applicationService.updateApplication(id, tenantId, request);
        return ResponseEntity.ok(application);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteApplication(
            @PathVariable UUID id,
            @RequestAttribute("tenantId") UUID tenantId) {
        
        applicationService.deleteApplication(id, tenantId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/stats/daily")
    public ResponseEntity<DailyStatsResponse> getDailyStats(
            @RequestAttribute("userId") UUID userId,
            @RequestAttribute("tenantId") UUID tenantId) {
        
        DailyStatsResponse stats = applicationService.getDailyStats(userId, tenantId);
        return ResponseEntity.ok(stats);
    }

    @GetMapping("/stats/overview")
    public ResponseEntity<ApplicationStatsResponse> getApplicationStats(
            @RequestAttribute("userId") UUID userId,
            @RequestAttribute("tenantId") UUID tenantId) {
        
        ApplicationStatsResponse stats = applicationService.getApplicationStats(userId, tenantId);
        return ResponseEntity.ok(stats);
    }

    @GetMapping("/check")
    public ResponseEntity<Map<String, Boolean>> checkIfApplied(
            @RequestParam String externalJobId,
            @RequestAttribute("userId") UUID userId,
            @RequestAttribute("tenantId") UUID tenantId) {
        
        boolean applied = applicationService.checkIfApplied(userId, tenantId, externalJobId);
        return ResponseEntity.ok(Map.of("applied", applied));
    }

    @GetMapping("/follow-ups")
    public ResponseEntity<?> getFollowUps(
            @RequestParam(required = false) LocalDate date,
            @RequestAttribute("userId") UUID userId,
            @RequestAttribute("tenantId") UUID tenantId) {
        
        LocalDate targetDate = date != null ? date : LocalDate.now();
        var followUps = applicationService.getFollowUps(userId, tenantId, targetDate);
        return ResponseEntity.ok(followUps);
    }
}
