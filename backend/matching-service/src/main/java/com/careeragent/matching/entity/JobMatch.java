package com.careeragent.matching.entity;

import com.careeragent.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "job_matches")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class JobMatch extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "resume_id", nullable = false)
    private UUID resumeId;

    @Column(name = "job_id", nullable = false)
    private UUID jobId;

    @Column(name = "match_score", nullable = false)
    private Integer matchScore;

    @Column(name = "recommendation", nullable = false)
    private Boolean recommendation;

    @Column(name = "skill_match_score")
    private Integer skillMatchScore;

    @Column(name = "experience_match_score")
    private Integer experienceMatchScore;

    @Column(name = "location_match_score")
    private Integer locationMatchScore;

    @Column(name = "salary_match_score")
    private Integer salaryMatchScore;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "match_details", columnDefinition = "jsonb")
    private MatchDetails matchDetails;

    @Column(name = "viewed", nullable = false)
    private Boolean viewed = false;

    @Column(name = "applied", nullable = false)
    private Boolean applied = false;

    @Column(name = "saved", nullable = false)
    private Boolean saved = false;

    @Column(name = "rejected", nullable = false)
    private Boolean rejected = false;

    @Column(name = "rejection_reason")
    private String rejectionReason;

    @Getter
    @Setter
    public static class MatchDetails {
        private Double skillSimilarity;
        private Double experienceGap;
        private Double locationMatch;
        private Double salaryFit;
        private Map<String, Double> skillScores;
        private String[] matchedSkills;
        private String[] missingSkills;
        private String analysis;
    }
}
