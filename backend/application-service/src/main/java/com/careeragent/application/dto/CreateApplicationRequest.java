package com.careeragent.application.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;
import java.util.UUID;

@Data
public class CreateApplicationRequest {

    private UUID jobId;
    private String externalJobId;
    private UUID resumeId;

    @NotBlank(message = "Job title is required")
    private String jobTitle;

    @NotBlank(message = "Company name is required")
    private String company;

    private String location;
    private String jobUrl;
    private String platform;
    private Integer matchScore;
    private String source;
    private String notes;
    private ApplicationMetadataRequest metadata;

    @Data
    public static class ApplicationMetadataRequest {
        private String jobDescription;
        private String salaryRange;
        private String employmentType;
        private Boolean remote;
        private List<String> skills;
    }
}
