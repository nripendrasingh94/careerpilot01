package com.careeragent.application.dto;

import com.careeragent.application.entity.Application;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationResponse {

    private UUID id;
    private UUID userId;
    private UUID jobId;
    private String externalJobId;
    private String jobTitle;
    private String company;
    private String location;
    private String jobUrl;
    private String platform;
    private Application.ApplicationStatus status;
    private Integer matchScore;
    private LocalDateTime appliedAt;
    private String source;
    private String notes;
    private LocalDate followUpDate;
    private Boolean archived;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
