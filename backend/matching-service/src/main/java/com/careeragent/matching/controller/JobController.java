package com.careeragent.matching.controller;

import com.careeragent.matching.dto.CreateJobRequest;
import com.careeragent.matching.entity.Job;
import com.careeragent.matching.entity.JobMatch;
import com.careeragent.matching.service.JobManagementService;
import com.careeragent.matching.service.JobMatchingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/jobs")
@RequiredArgsConstructor
public class JobController {

    private final JobManagementService jobManagementService;
    private final JobMatchingService jobMatchingService;

    @PostMapping
    public ResponseEntity<Job> createJob(
            @Valid @RequestBody CreateJobRequest request,
            @RequestAttribute("userId") UUID userId,
            @RequestAttribute("tenantId") UUID tenantId) {
        
        Job job = jobManagementService.createJob(request, userId, tenantId);
        return ResponseEntity.status(HttpStatus.CREATED).body(job);
    }

    @GetMapping
    public ResponseEntity<Page<Job>> getUserJobs(
            @RequestAttribute("userId") UUID userId,
            @RequestAttribute("tenantId") UUID tenantId,
            Pageable pageable) {
        
        Page<Job> jobs = jobManagementService.getUserJobs(userId, tenantId, pageable);
        return ResponseEntity.ok(jobs);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Job> getJob(
            @PathVariable UUID id,
            @RequestAttribute("tenantId") UUID tenantId) {
        
        Job job = jobManagementService.getJob(id, tenantId);
        return ResponseEntity.ok(job);
    }

    @GetMapping("/search")
    public ResponseEntity<Page<Job>> searchJobs(
            @RequestParam String query,
            @RequestAttribute("tenantId") UUID tenantId,
            Pageable pageable) {
        
        Page<Job> jobs = jobManagementService.searchJobs(tenantId, query, pageable);
        return ResponseEntity.ok(jobs);
    }

    @PostMapping("/{id}/applied")
    public ResponseEntity<Void> markJobAsApplied(
            @PathVariable UUID id,
            @RequestAttribute("tenantId") UUID tenantId) {
        
        jobManagementService.markJobAsApplied(id, tenantId);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteJob(
            @PathVariable UUID id,
            @RequestAttribute("tenantId") UUID tenantId) {
        
        jobManagementService.deleteJob(id, tenantId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{jobId}/match")
    public ResponseEntity<JobMatch> calculateMatch(
            @PathVariable UUID jobId,
            @RequestParam UUID resumeId,
            @RequestAttribute("userId") UUID userId,
            @RequestAttribute("tenantId") UUID tenantId,
            @RequestBody Map<String, Object> resumeData) {
        
        List<String> skills = (List<String>) resumeData.get("skills");
        Integer yearsExp = (Integer) resumeData.get("yearsOfExperience");
        String location = (String) resumeData.get("location");
        
        // Note: In production, fetch resume embedding from resume-service
        // For now, pass null and let the service handle it
        JobMatch match = jobMatchingService.calculateMatch(
                jobId, resumeId, userId, tenantId, 
                skills, yearsExp, location, null);
        
        return ResponseEntity.ok(match);
    }

    @GetMapping("/{jobId}/match-status")
    public ResponseEntity<JobMatch> getMatchStatus(
            @PathVariable UUID jobId,
            @RequestParam UUID resumeId,
            @RequestAttribute("tenantId") UUID tenantId) {
        
        // This would typically fetch from repository
        // For now return not implemented
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }
}
