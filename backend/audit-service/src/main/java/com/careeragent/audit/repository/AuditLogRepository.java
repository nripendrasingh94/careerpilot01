package com.careeragent.audit.repository;

import com.careeragent.audit.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {

    Page<AuditLog> findByTenantIdOrderByTimestampDesc(UUID tenantId, Pageable pageable);

    Page<AuditLog> findByUserIdAndTenantIdOrderByTimestampDesc(UUID userId, UUID tenantId, Pageable pageable);

    @Query("SELECT a FROM AuditLog a WHERE a.tenantId = :tenantId " +
           "AND a.timestamp BETWEEN :startDate AND :endDate " +
           "ORDER BY a.timestamp DESC")
    Page<AuditLog> findByTenantIdAndDateRange(@Param("tenantId") UUID tenantId,
                                               @Param("startDate") LocalDateTime startDate,
                                               @Param("endDate") LocalDateTime endDate,
                                               Pageable pageable);

    @Query("SELECT a FROM AuditLog a WHERE a.tenantId = :tenantId " +
           "AND a.action = :action " +
           "ORDER BY a.timestamp DESC")
    Page<AuditLog> findByTenantIdAndAction(@Param("tenantId") UUID tenantId,
                                           @Param("action") String action,
                                           Pageable pageable);

    @Query("SELECT a FROM AuditLog a WHERE a.tenantId = :tenantId " +
           "AND a.resourceType = :resourceType " +
           "AND a.resourceId = :resourceId " +
           "ORDER BY a.timestamp DESC")
    List<AuditLog> findByResource(@Param("tenantId") UUID tenantId,
                                  @Param("resourceType") String resourceType,
                                  @Param("resourceId") String resourceId);

    @Query("SELECT a FROM AuditLog a WHERE a.tenantId = :tenantId " +
           "AND a.gdprRelevant = true " +
           "ORDER BY a.timestamp DESC")
    Page<AuditLog> findGdprRelevantLogs(@Param("tenantId") UUID tenantId, Pageable pageable);

    @Query("SELECT COUNT(a) FROM AuditLog a WHERE a.tenantId = :tenantId " +
           "AND a.userId = :userId AND a.timestamp >= :since")
    long countByUserSince(@Param("tenantId") UUID tenantId,
                         @Param("userId") UUID userId,
                         @Param("since") LocalDateTime since);

    @Query("SELECT a.action, COUNT(a) FROM AuditLog a WHERE a.tenantId = :tenantId " +
           "AND a.timestamp >= :since GROUP BY a.action")
    List<Object[]> countActionsByType(@Param("tenantId") UUID tenantId,
                                      @Param("since") LocalDateTime since);

    List<AuditLog> findByRetentionUntilBefore(LocalDateTime date);
}
