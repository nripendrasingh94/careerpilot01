package com.careeragent.matching.dto;

import com.careeragent.matching.entity.Job;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
public class CreateJobRequest {

    private String externalId;

    @NotBlank(message = "Job title is required")
    private String title;

    @NotBlank(message = "Company name is required")
    private String company;

    @NotBlank(message = "Job description is required")
    private String description;

    private String location;
    private Job.RemoteType remoteType;
    private Job.EmploymentType employmentType;
    private Integer salaryMin;
    private Integer salaryMax;
    private String salaryCurrency;
    private Job.SalaryPeriod salaryPeriod;
    private String url;
    private String source;
    private LocalDate postedDate;
    private Job.JobRequirements requirements;
    private List<String> requiredSkills;
}
