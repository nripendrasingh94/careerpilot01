package com.careeragent.resume.repository;

import com.careeragent.resume.entity.AiUsageLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface AiUsageLogRepository extends JpaRepository<AiUsageLog, UUID> {

    List<AiUsageLog> findByUserIdAndTenantIdOrderByTimestampDesc(UUID userId, UUID tenantId);

    Page<AiUsageLog> findByTenantIdOrderByTimestampDesc(UUID tenantId, Pageable pageable);

    @Query("SELECT COALESCE(SUM(a.totalTokens), 0) FROM AiUsageLog a WHERE a.userId = :userId AND a.tenantId = :tenantId AND a.timestamp >= :startDate")
    Long sumTokensByUserIdAndDateRange(@Param("userId") UUID userId, 
                                       @Param("tenantId") UUID tenantId, 
                                       @Param("startDate") LocalDateTime startDate);

    @Query("SELECT COALESCE(SUM(a.costEstimate), 0) FROM AiUsageLog a WHERE a.userId = :userId AND a.tenantId = :tenantId AND a.timestamp >= :startDate")
    BigDecimal sumCostByUserIdAndDateRange(@Param("userId") UUID userId, 
                                           @Param("tenantId") UUID tenantId, 
                                           @Param("startDate") LocalDateTime startDate);

    @Query("SELECT a.feature, SUM(a.totalTokens), SUM(a.costEstimate) FROM AiUsageLog a WHERE a.tenantId = :tenantId AND a.timestamp >= :startDate GROUP BY a.feature")
    List<Object[]> getUsageByFeature(@Param("tenantId") UUID tenantId, @Param("startDate") LocalDateTime startDate);

    @Query("SELECT COUNT(a) FROM AiUsageLog a WHERE a.userId = :userId AND a.tenantId = :tenantId AND a.success = false AND a.timestamp >= :startDate")
    Long countFailuresByUserIdAndDateRange(@Param("userId") UUID userId, 
                                           @Param("tenantId") UUID tenantId, 
                                           @Param("startDate") LocalDateTime startDate);
}
