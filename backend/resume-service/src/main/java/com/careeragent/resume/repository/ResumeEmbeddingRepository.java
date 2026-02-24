package com.careeragent.resume.repository;

import com.careeragent.resume.entity.ResumeEmbedding;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface ResumeEmbeddingRepository extends JpaRepository<ResumeEmbedding, UUID> {

    Optional<ResumeEmbedding> findByResumeId(UUID resumeId);

    Optional<ResumeEmbedding> findByResumeIdAndTenantId(UUID resumeId, UUID tenantId);

    @Query(value = "SELECT r.id, r.user_id, 1 - (r.embedding <=> :embedding) as similarity " +
                   "FROM resume_embeddings r " +
                   "WHERE r.tenant_id = :tenantId AND 1 - (r.embedding <=> :embedding) > :threshold " +
                   "ORDER BY similarity DESC " +
                   "LIMIT :limit", nativeQuery = true)
    Object[] findSimilarEmbeddings(@Param("tenantId") UUID tenantId,
                                   @Param("embedding") float[] embedding,
                                   @Param("threshold") double threshold,
                                   @Param("limit") int limit);

    void deleteByResumeId(UUID resumeId);
}
