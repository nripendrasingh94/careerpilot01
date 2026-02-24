package com.careeragent.resume.controller;

import com.careeragent.resume.entity.Resume;
import com.careeragent.resume.service.AtsScoringService;
import com.careeragent.resume.service.ResumeProcessingService;
import com.careeragent.resume.service.S3FileStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URL;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/resumes")
@RequiredArgsConstructor
public class ResumeController {

    private final ResumeProcessingService resumeProcessingService;
    private final S3FileStorageService s3StorageService;
    private final AtsScoringService atsScoringService;

    @PostMapping
    public ResponseEntity<Resume> uploadResume(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "isPrimary", defaultValue = "false") boolean isPrimary,
            @RequestAttribute("userId") UUID userId,
            @RequestAttribute("tenantId") UUID tenantId) {
        
        log.info("Uploading resume for user: {}", userId);
        Resume resume = resumeProcessingService.uploadResume(file, userId, tenantId, isPrimary);
        return ResponseEntity.status(HttpStatus.CREATED).body(resume);
    }

    @GetMapping
    public ResponseEntity<List<Resume>> getUserResumes(
            @RequestAttribute("userId") UUID userId,
            @RequestAttribute("tenantId") UUID tenantId) {
        
        List<Resume> resumes = resumeProcessingService.getUserResumes(userId, tenantId);
        return ResponseEntity.ok(resumes);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Resume> getResume(
            @PathVariable UUID id,
            @RequestAttribute("tenantId") UUID tenantId) {
        
        Resume resume = resumeProcessingService.getResume(id, tenantId);
        return ResponseEntity.ok(resume);
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<Map<String, String>> getDownloadUrl(
            @PathVariable UUID id,
            @RequestAttribute("tenantId") UUID tenantId) {
        
        Resume resume = resumeProcessingService.getResume(id, tenantId);
        URL presignedUrl = s3StorageService.getPresignedUrl(resume.getFileUrl());
        
        return ResponseEntity.ok(Map.of(
                "downloadUrl", presignedUrl.toString(),
                "fileName", resume.getFileName()
        ));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteResume(
            @PathVariable UUID id,
            @RequestAttribute("tenantId") UUID tenantId) {
        
        resumeProcessingService.deleteResume(id, tenantId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/primary")
    public ResponseEntity<Void> setPrimaryResume(
            @PathVariable UUID id,
            @RequestAttribute("userId") UUID userId,
            @RequestAttribute("tenantId") UUID tenantId) {
        
        resumeProcessingService.setPrimaryResume(id, userId, tenantId);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{id}/ats-score")
    public ResponseEntity<Map<String, Object>> getAtsScore(
            @PathVariable UUID id,
            @RequestAttribute("tenantId") UUID tenantId) {
        
        Resume resume = resumeProcessingService.getResume(id, tenantId);
        
        List<String> suggestions = atsScoringService.getImprovementSuggestions(
                resume.getParsedData(), 
                resume.getRawText()
        );
        
        return ResponseEntity.ok(Map.of(
                "score", resume.getAtsScore() != null ? resume.getAtsScore() : 0,
                "suggestions", suggestions,
                "processingStatus", resume.getProcessingStatus()
        ));
    }

    @PostMapping("/{id}/reprocess")
    public ResponseEntity<Void> reprocessResume(
            @PathVariable UUID id,
            @RequestAttribute("tenantId") UUID tenantId) {
        
        resumeProcessingService.processResume(id);
        return ResponseEntity.accepted().build();
    }
}
