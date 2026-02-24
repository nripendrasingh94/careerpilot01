package com.careeragent.matching.repository;

import com.careeragent.matching.entity.Job;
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
public interface JobRepository extends JpaRepository<Job, UUID> {

    Optional<Job> findByExternalIdAndTenantId(String externalId, UUID tenantId);

    Page<Job> findByUserIdAndTenantIdAndActiveTrueAndDeletedFalse(UUID userId, UUID tenantId, Pageable pageable);

    List<Job> findByUserIdAndTenantIdAndActiveTrueAndAppliedFalseAndDeletedFalse(UUID userId, UUID tenantId);

    @Query("SELECT j FROM Job j WHERE j.tenantId = :tenantId AND j.active = true AND j.deleted = false " +
           "AND (LOWER(j.title) LIKE LOWER(CONCAT('%', :query, '%')) " +
           "OR LOWER(j.company) LIKE LOWER(CONCAT('%', :query, '%')) " +
           "OR LOWER(j.description) LIKE LOWER(CONCAT('%', :query, '%')))" )
    Page<Job> searchJobs(@Param("tenantId") UUID tenantId, 
                         @Param("query") String query, 
                         Pageable pageable);

    @Query("SELECT COUNT(j) FROM Job j WHERE j.userId = :userId AND j.tenantId = :tenantId AND j.deleted = false")
    long countByUserIdAndTenantId(@Param("userId") UUID userId, @Param("tenantId") UUID tenantId);

    List<Job> findByAppliedTrueAndUserIdAndTenantId(UUID userId, UUID tenantId);
}
