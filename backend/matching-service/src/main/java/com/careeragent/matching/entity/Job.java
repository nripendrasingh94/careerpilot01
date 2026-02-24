package com.careeragent.matching.entity;

import com.careeragent.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "jobs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Job extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "external_id")
    private String externalId;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "company", nullable = false)
    private String company;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "location")
    private String location;

    @Column(name = "remote_type")
    @Enumerated(EnumType.STRING)
    private RemoteType remoteType = RemoteType.UNKNOWN;

    @Column(name = "employment_type")
    @Enumerated(EnumType.STRING)
    private EmploymentType employmentType = EmploymentType.FULL_TIME;

    @Column(name = "salary_min")
    private Integer salaryMin;

    @Column(name = "salary_max")
    private Integer salaryMax;

    @Column(name = "salary_currency")
    private String salaryCurrency = "USD";

    @Column(name = "salary_period")
    @Enumerated(EnumType.STRING)
    private SalaryPeriod salaryPeriod = SalaryPeriod.YEARLY;

    @Column(name = "url")
    private String url;

    @Column(name = "source")
    private String source;

    @Column(name = "posted_date")
    private LocalDate postedDate;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "requirements", columnDefinition = "jsonb")
    private JobRequirements requirements;

    @Column(name = "embedding_id")
    private UUID embeddingId;

    @Column(name = "active", nullable = false)
    private Boolean active = true;

    @Column(name = "applied", nullable = false)
    private Boolean applied = false;

    public enum RemoteType {
        ONSITE,
        REMOTE,
        HYBRID,
        UNKNOWN
    }

    public enum EmploymentType {
        FULL_TIME,
        PART_TIME,
        CONTRACT,
        INTERNSHIP,
        TEMPORARY
    }

    public enum SalaryPeriod {
        HOURLY,
        MONTHLY,
        YEARLY
    }

    @Getter
    @Setter
    public static class JobRequirements {
        private List<String> requiredSkills;
        private List<String> preferredSkills;
        private Integer minYearsExperience;
        private Integer maxYearsExperience;
        private List<String> educationRequirements;
        private List<String> certifications;
        private Map<String, Object> raw;
    }
}
