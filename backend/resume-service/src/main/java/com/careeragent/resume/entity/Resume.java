package com.careeragent.resume.entity;

import com.careeragent.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "resumes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Resume extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "file_url", nullable = false)
    private String fileUrl;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "file_size")
    private Long fileSize;

    @Column(name = "content_type")
    private String contentType;

    @Column(name = "raw_text", columnDefinition = "TEXT")
    private String rawText;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "parsed_data", columnDefinition = "jsonb")
    private ParsedResumeData parsedData;

    @Column(name = "ats_score")
    private Integer atsScore;

    @Column(name = "embedding_id")
    private UUID embeddingId;

    @Column(name = "is_primary", nullable = false)
    private Boolean isPrimary = false;

    @Column(name = "processing_status", nullable = false)
    @Enumerated(EnumType.STRING)
    private ProcessingStatus processingStatus = ProcessingStatus.PENDING;

    @Column(name = "processing_error")
    private String processingError;

    public enum ProcessingStatus {
        PENDING,
        PROCESSING,
        COMPLETED,
        FAILED
    }

    @Getter
    @Setter
    public static class ParsedResumeData {
        private String fullName;
        private String email;
        private String phone;
        private String location;
        private String summary;
        private List<Experience> experiences;
        private List<Education> education;
        private List<String> skills;
        private List<String> certifications;
        private Integer yearsOfExperience;
        private Map<String, Object> raw;
    }

    @Getter
    @Setter
    public static class Experience {
        private String company;
        private String title;
        private String location;
        private String startDate;
        private String endDate;
        private Boolean current;
        private String description;
        private List<String> achievements;
    }

    @Getter
    @Setter
    public static class Education {
        private String institution;
        private String degree;
        private String field;
        private String startDate;
        private String endDate;
        private String gpa;
    }
}
