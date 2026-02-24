package com.careeragent.resume.service;

import com.careeragent.common.exception.CareerAgentException;
import com.careeragent.resume.client.OpenAiClient;
import com.careeragent.resume.entity.AiUsageLog;
import com.careeragent.resume.entity.Resume;
import com.careeragent.resume.entity.ResumeEmbedding;
import com.careeragent.resume.repository.AiUsageLogRepository;
import com.careeragent.resume.repository.ResumeEmbeddingRepository;
import com.careeragent.resume.repository.ResumeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResumeProcessingService {

    private final ResumeRepository resumeRepository;
    private final ResumeEmbeddingRepository embeddingRepository;
    private final AiUsageLogRepository aiUsageLogRepository;
    private final S3FileStorageService s3StorageService;
    private final PdfTextExtractionService pdfTextExtractionService;
    private final AtsScoringService atsScoringService;
    private final OpenAiClient openAiClient;

    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024; // 10MB
    private static final int MAX_RESUMES_PER_USER = 10;

    @Transactional
    public Resume uploadResume(MultipartFile file, UUID userId, UUID tenantId, boolean isPrimary) {
        // Validate file
        validateFile(file);

        // Check resume limit
        long resumeCount = resumeRepository.countByUserIdAndTenantId(userId, tenantId);
        if (resumeCount >= MAX_RESUMES_PER_USER) {
            throw new CareerAgentException("Maximum number of resumes (" + MAX_RESUMES_PER_USER + ") reached. Please delete an existing resume first.", HttpStatus.BAD_REQUEST);
        }

        try {
            // Extract text from PDF
            String rawText = pdfTextExtractionService.extractText(file);
            
            if (rawText == null || rawText.trim().isEmpty()) {
                throw new CareerAgentException("Could not extract text from PDF. Please ensure the file is not corrupted or scanned image.", HttpStatus.BAD_REQUEST);
            }

            // Upload to S3
            String s3Key = s3StorageService.uploadFile(file, userId, tenantId);

            // Create resume entity
            Resume resume = new Resume();
            resume.setTenantId(tenantId);
            resume.setUserId(userId);
            resume.setFileUrl(s3Key);
            resume.setFileName(file.getOriginalFilename());
            resume.setFileSize(file.getSize());
            resume.setContentType(file.getContentType());
            resume.setRawText(rawText);
            resume.setProcessingStatus(Resume.ProcessingStatus.PENDING);
            
            // Handle primary flag
            if (isPrimary) {
                resumeRepository.clearPrimaryFlag(userId, tenantId);
                resume.setIsPrimary(true);
            } else {
                resume.setIsPrimary(resumeCount == 0); // First resume is primary by default
            }

            resume = resumeRepository.save(resume);
            final UUID savedResumeId = resume.getId();

            // Process resume asynchronously
            CompletableFuture.runAsync(() -> processResume(savedResumeId));

            log.info("Resume uploaded successfully: {} for user: {}", savedResumeId, userId);
            return resume;

        } catch (Exception e) {
            log.error("Failed to upload resume", e);
            throw new CareerAgentException("Failed to upload resume: " + e.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Transactional
    public void processResume(UUID resumeId) {
        Resume resume = resumeRepository.findById(resumeId)
                .orElseThrow(() -> new RuntimeException("Resume not found: " + resumeId));

        try {
            resume.setProcessingStatus(Resume.ProcessingStatus.PROCESSING);
            resumeRepository.save(resume);

            // Parse resume with OpenAI
            String resumeText = resume.getRawText();
            
            openAiClient.parseResume(resumeText, resume.getUserId(), resume.getTenantId(),
                    (usageLog, parsedData) -> {
                        // Save AI usage log
                        aiUsageLogRepository.save(usageLog);
                        
                        if (parsedData != null) {
                            resume.setParsedData(parsedData);
                            
                            // Calculate ATS score
                            int atsScore = atsScoringService.calculateAtsScore(parsedData, resumeText);
                            resume.setAtsScore(atsScore);
                            
                            resume.setProcessingStatus(Resume.ProcessingStatus.COMPLETED);
                        } else {
                            resume.setProcessingStatus(Resume.ProcessingStatus.FAILED);
                            resume.setProcessingError("Failed to parse resume data");
                        }
                        
                        resumeRepository.save(resume);
                    })
                    .block();

            // Generate embedding
            generateEmbedding(resume);

        } catch (Exception e) {
            log.error("Failed to process resume: {}", resumeId, e);
            resume.setProcessingStatus(Resume.ProcessingStatus.FAILED);
            resume.setProcessingError(e.getMessage());
            resumeRepository.save(resume);
        }
    }

    private void generateEmbedding(Resume resume) {
        try {
            // Create embedding text from parsed data
            StringBuilder embeddingText = new StringBuilder();
            
            if (resume.getParsedData() != null) {
                Resume.ParsedResumeData data = resume.getParsedData();
                
                if (data.getSummary() != null) {
                    embeddingText.append(data.getSummary()).append(" ");
                }
                
                if (data.getSkills() != null) {
                    embeddingText.append(String.join(" ", data.getSkills())).append(" ");
                }
                
                if (data.getExperiences() != null) {
                    for (Resume.Experience exp : data.getExperiences()) {
                        if (exp.getTitle() != null) embeddingText.append(exp.getTitle()).append(" ");
                        if (exp.getDescription() != null) embeddingText.append(exp.getDescription()).append(" ");
                    }
                }
            }

            if (embeddingText.length() == 0) {
                embeddingText.append(resume.getRawText());
            }

            openAiClient.generateEmbedding(embeddingText.toString(), resume.getUserId(), resume.getTenantId(),
                    (usageLog, embedding) -> {
                        // Save AI usage log
                        aiUsageLogRepository.save(usageLog);
                        
                        if (embedding != null && embedding.length > 0) {
                            // Save embedding
                            ResumeEmbedding resumeEmbedding = new ResumeEmbedding();
                            resumeEmbedding.setTenantId(resume.getTenantId());
                            resumeEmbedding.setResumeId(resume.getId());
                            resumeEmbedding.setUserId(resume.getUserId());
                            resumeEmbedding.setEmbedding(embedding);
                            resumeEmbedding.setModel("text-embedding-3-large");
                            
                            embeddingRepository.save(resumeEmbedding);
                            
                            resume.setEmbeddingId(resumeEmbedding.getId());
                            resumeRepository.save(resume);
                            
                            log.info("Embedding generated for resume: {}", resume.getId());
                        }
                    })
                    .block();

        } catch (Exception e) {
            log.error("Failed to generate embedding for resume: {}", resume.getId(), e);
            // Don't fail the entire processing, just log the error
        }
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new CareerAgentException("File is required", HttpStatus.BAD_REQUEST);
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new CareerAgentException("File size exceeds maximum limit of 10MB", HttpStatus.BAD_REQUEST);
        }

        String contentType = file.getContentType();
        String filename = file.getOriginalFilename();
        
        if (contentType == null || !contentType.equals("application/pdf")) {
            if (filename == null || !filename.toLowerCase().endsWith(".pdf")) {
                throw new CareerAgentException("Only PDF files are supported", HttpStatus.BAD_REQUEST);
            }
        }
    }

    @Transactional(readOnly = true)
    public Resume getResume(UUID resumeId, UUID tenantId) {
        return resumeRepository.findByIdAndTenantId(resumeId, tenantId)
                .orElseThrow(() -> new CareerAgentException("Resume not found", HttpStatus.NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public List<Resume> getUserResumes(UUID userId, UUID tenantId) {
        return resumeRepository.findByUserIdAndTenantId(userId, tenantId);
    }

    @Transactional
    public void deleteResume(UUID resumeId, UUID tenantId) {
        Resume resume = resumeRepository.findByIdAndTenantId(resumeId, tenantId)
                .orElseThrow(() -> new CareerAgentException("Resume not found", HttpStatus.NOT_FOUND));

        // Delete from S3
        try {
            s3StorageService.deleteFile(resume.getFileUrl());
        } catch (Exception e) {
            log.error("Failed to delete file from S3: {}", resume.getFileUrl(), e);
        }

        // Delete embedding
        if (resume.getEmbeddingId() != null) {
            embeddingRepository.deleteById(resume.getEmbeddingId());
        }

        // Soft delete resume
        resume.setDeleted(true);
        resumeRepository.save(resume);

        log.info("Resume deleted: {}", resumeId);
    }

    @Transactional
    public void setPrimaryResume(UUID resumeId, UUID userId, UUID tenantId) {
        Resume resume = resumeRepository.findByIdAndTenantId(resumeId, tenantId)
                .orElseThrow(() -> new CareerAgentException("Resume not found", HttpStatus.NOT_FOUND));

        if (!resume.getUserId().equals(userId)) {
            throw new CareerAgentException("Unauthorized", HttpStatus.FORBIDDEN);
        }

        resumeRepository.clearPrimaryFlag(userId, tenantId);
        resume.setIsPrimary(true);
        resumeRepository.save(resume);

        log.info("Primary resume set: {} for user: {}", resumeId, userId);
    }
}
