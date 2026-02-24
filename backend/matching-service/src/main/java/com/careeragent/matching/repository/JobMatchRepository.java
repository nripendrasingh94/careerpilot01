package com.careeragent.matching.repository;

import com.careeragent.matching.entity.JobMatch;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface JobMatchRepository extends JpaRepository<JobMatch, UUID> {

    Optional<JobMatch> findByJobIdAndResumeIdAndTenantId(UUID jobId, UUID resumeId, UUID tenantId);

    Page<JobMatch> findByUserIdAndTenantIdAndRecommendationTrueOrderByMatchScoreDesc(
            UUID userId, UUID tenantId, Pageable pageable);

    List<JobMatch> findTop10ByUserIdAndTenantIdAndRecommendationTrueAndViewedFalseAndRejectedFalseOrderByMatchScoreDesc(
            UUID userId, UUID tenantId);

    @Query("SELECT jm FROM JobMatch jm WHERE jm.userId = :userId AND jm.tenantId = :tenantId " +
           "AND jm.recommendation = true AND jm.matchScore >= :minScore " +
           "ORDER BY jm.matchScore DESC")
    List<JobMatch> findHighQualityMatches(@Param("userId") UUID userId, 
                                          @Param("tenantId") UUID tenantId, 
                                          @Param("minScore") Integer minScore);

    @Query("SELECT AVG(jm.matchScore) FROM JobMatch jm WHERE jm.userId = :userId AND jm.tenantId = :tenantId")
    Double calculateAverageMatchScore(@Param("userId") UUID userId, @Param("tenantId") UUID tenantId);

    long countByUserIdAndTenantIdAndAppliedTrue(UUID userId, UUID tenantId);

    long countByUserIdAndTenantIdAndSavedTrue(UUID userId, UUID tenantId);
}
