package com.careeragent.application.repository;

import com.careeragent.application.entity.Application;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ApplicationRepository extends JpaRepository<Application, UUID> {

    Page<Application> findByUserIdAndTenantIdAndDeletedFalse(UUID userId, UUID tenantId, Pageable pageable);

    Page<Application> findByUserIdAndTenantIdAndStatusAndDeletedFalse(
            UUID userId, UUID tenantId, Application.ApplicationStatus status, Pageable pageable);

    Optional<Application> findByIdAndTenantId(UUID id, UUID tenantId);

    @Query("SELECT a FROM Application a WHERE a.userId = :userId AND a.tenantId = :tenantId " +
           "AND (LOWER(a.jobTitle) LIKE LOWER(CONCAT('%', :query, '%')) " +
           "OR LOWER(a.company) LIKE LOWER(CONCAT('%', :query, '%'))) " +
           "AND a.deleted = false")
    Page<Application> searchApplications(@Param("userId") UUID userId,
                                         @Param("tenantId") UUID tenantId,
                                         @Param("query") String query,
                                         Pageable pageable);

    @Query("SELECT COUNT(a) FROM Application a WHERE a.userId = :userId AND a.tenantId = :tenantId " +
           "AND a.appliedAt >= :startOfDay AND a.appliedAt < :endOfDay AND a.deleted = false")
    long countByUserIdAndTenantIdAndAppliedAtBetween(@Param("userId") UUID userId,
                                                     @Param("tenantId") UUID tenantId,
                                                     @Param("startOfDay") LocalDateTime startOfDay,
                                                     @Param("endOfDay") LocalDateTime endOfDay);

    @Query("SELECT COUNT(a) FROM Application a WHERE a.userId = :userId AND a.tenantId = :tenantId " +
           "AND a.platform = :platform AND a.appliedAt >= :startOfDay AND a.appliedAt < :endOfDay AND a.deleted = false")
    long countByUserIdAndTenantIdAndPlatformAndAppliedAtBetween(@Param("userId") UUID userId,
                                                                @Param("tenantId") UUID tenantId,
                                                                @Param("platform") String platform,
                                                                @Param("startOfDay") LocalDateTime startOfDay,
                                                                @Param("endOfDay") LocalDateTime endOfDay);

    boolean existsByUserIdAndTenantIdAndExternalJobIdAndDeletedFalse(UUID userId, UUID tenantId, String externalJobId);

    boolean existsByUserIdAndTenantIdAndJobUrlAndDeletedFalse(UUID userId, UUID tenantId, String jobUrl);

    @Query("SELECT a.status, COUNT(a) FROM Application a WHERE a.userId = :userId AND a.tenantId = :tenantId " +
           "AND a.deleted = false GROUP BY a.status")
    List<Object[]> countByStatus(@Param("userId") UUID userId, @Param("tenantId") UUID tenantId);

    @Query("SELECT a.platform, COUNT(a) FROM Application a WHERE a.userId = :userId AND a.tenantId = :tenantId " +
           "AND a.deleted = false GROUP BY a.platform")
    List<Object[]> countByPlatform(@Param("userId") UUID userId, @Param("tenantId") UUID tenantId);

    List<Application> findByUserIdAndTenantIdAndFollowUpDateAndDeletedFalse(
            UUID userId, UUID tenantId, java.time.LocalDate followUpDate);
}
