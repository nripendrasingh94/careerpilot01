package com.careeragent.application.entity;

import com.careeragent.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "applications")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Application extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "resume_id")
    private UUID resumeId;

    @Column(name = "job_id")
    private UUID jobId;

    @Column(name = "external_job_id")
    private String externalJobId;

    @Column(name = "job_title", nullable = false)
    private String jobTitle;

    @Column(name = "company", nullable = false)
    private String company;

    @Column(name = "location")
    private String location;

    @Column(name = "job_url")
    private String jobUrl;

    @Column(name = "platform", nullable = false)
    private String platform;

    @Column(name = "status", nullable = false)
    @Enumerated(EnumType.STRING)
    private ApplicationStatus status = ApplicationStatus.APPLIED;

    @Column(name = "match_score")
    private Integer matchScore;

    @Column(name = "applied_at", nullable = false)
    private LocalDateTime appliedAt;

    @Column(name = "source")
    private String source;

    @Column(name = "notes", length = 2000)
    private String notes;

    @Column(name = "follow_up_date")
    private LocalDate followUpDate;

    @Column(name = "archived", nullable = false)
    private Boolean archived = false;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata", columnDefinition = "jsonb")
    private ApplicationMetadata metadata;

    @OneToMany(mappedBy = "application", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @OrderBy("changedAt DESC")
    private List<ApplicationStatusHistory> statusHistory = new ArrayList<>();

    public enum ApplicationStatus {
        APPLIED,
        SCREENING,
        PHONE_SCREEN,
        TECHNICAL_INTERVIEW,
        ONSITE_INTERVIEW,
        FINAL_INTERVIEW,
        OFFER_RECEIVED,
        OFFER_ACCEPTED,
        OFFER_DECLINED,
        REJECTED,
        WITHDRAWN,
        GHOSTED
    }

    @Getter
    @Setter
    public static class ApplicationMetadata {
        private String jobDescription;
        private String salaryRange;
        private String employmentType;
        private Boolean remote;
        private List<String> skills;
        private String coverLetter;
        private String referralName;
        private String recruiterName;
        private String recruiterEmail;
    }

    @PrePersist
    protected void onCreate() {
        if (appliedAt == null) {
            appliedAt = LocalDateTime.now();
        }
    }

    public void addStatusHistory(ApplicationStatus newStatus, String notes) {
        ApplicationStatusHistory history = new ApplicationStatusHistory();
        history.setApplication(this);
        history.setOldStatus(this.status);
        history.setNewStatus(newStatus);
        history.setNotes(notes);
        history.setChangedAt(LocalDateTime.now());
        this.statusHistory.add(history);
        this.status = newStatus;
    }
}
