package com.careeragent.audit.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "gdpr_deletion_requests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class GdprDeletionRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "request_type", nullable = false)
    @Enumerated(EnumType.STRING)
    private RequestType requestType;

    @Column(name = "status", nullable = false)
    @Enumerated(EnumType.STRING)
    private RequestStatus status = RequestStatus.PENDING;

    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "affected_entities", columnDefinition = "jsonb")
    private String affectedEntities;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "deletion_summary", columnDefinition = "jsonb")
    private String deletionSummary;

    @Column(name = "verified_by")
    private UUID verifiedBy;

    @Column(name = "verification_notes", length = 1000)
    private String verificationNotes;

    @Column(name = "reason", length = 500)
    private String reason;

    public enum RequestType {
        FULL_DELETION,      // Right to be forgotten
        PARTIAL_DELETION,   // Specific data removal
        ANONYMIZATION       // Anonymize instead of delete
    }

    public enum RequestStatus {
        PENDING,
        IN_PROGRESS,
        COMPLETED,
        FAILED,
        CANCELLED
    }

    @PrePersist
    protected void onCreate() {
        if (requestedAt == null) {
            requestedAt = LocalDateTime.now();
        }
    }
}
