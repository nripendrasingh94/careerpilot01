package com.careeragent.resume.repository;

import com.careeragent.resume.entity.Resume;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ResumeRepository extends JpaRepository<Resume, UUID> {

    List<Resume> findByUserIdAndTenantId(UUID userId, UUID tenantId);

    Optional<Resume> findByIdAndTenantId(UUID id, UUID tenantId);

    Page<Resume> findByUserIdAndTenantIdAndDeletedFalse(UUID userId, UUID tenantId, Pageable pageable);

    Optional<Resume> findByUserIdAndTenantIdAndIsPrimaryTrueAndDeletedFalse(UUID userId, UUID tenantId);

    @Modifying
    @Query("UPDATE Resume r SET r.isPrimary = false WHERE r.userId = :userId AND r.tenantId = :tenantId")
    void clearPrimaryFlag(@Param("userId") UUID userId, @Param("tenantId") UUID tenantId);

    @Query("SELECT COUNT(r) FROM Resume r WHERE r.userId = :userId AND r.tenantId = :tenantId AND r.deleted = false")
    long countByUserIdAndTenantId(@Param("userId") UUID userId, @Param("tenantId") UUID tenantId);

    List<Resume> findByProcessingStatus(Resume.ProcessingStatus status);
}
