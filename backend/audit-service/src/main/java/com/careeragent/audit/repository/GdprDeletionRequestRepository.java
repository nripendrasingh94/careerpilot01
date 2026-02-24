package com.careeragent.audit.repository;

import com.careeragent.audit.entity.GdprDeletionRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface GdprDeletionRequestRepository extends JpaRepository<GdprDeletionRequest, UUID> {

    List<GdprDeletionRequest> findByTenantIdAndUserIdOrderByRequestedAtDesc(UUID tenantId, UUID userId);

    Optional<GdprDeletionRequest> findByIdAndTenantId(UUID id, UUID tenantId);

    List<GdprDeletionRequest> findByStatus(GdprDeletionRequest.RequestStatus status);

    List<GdprDeletionRequest> findByTenantIdAndStatus(UUID tenantId, GdprDeletionRequest.RequestStatus status);
}
