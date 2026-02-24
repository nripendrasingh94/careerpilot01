package com.careeragent.matching.repository;

import com.careeragent.matching.entity.JobEmbedding;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface JobEmbeddingRepository extends JpaRepository<JobEmbedding, UUID> {

    Optional<JobEmbedding> findByJobId(UUID jobId);

    Optional<JobEmbedding> findByJobIdAndTenantId(UUID jobId, UUID tenantId);

    @Query(value = "SELECT j.id, j.job_id, 1 - (j.embedding <=> :embedding) as similarity " +
                   "FROM job_embeddings j " +
                   "WHERE j.tenant_id = :tenantId AND 1 - (j.embedding <=> :embedding) > :threshold " +
                   "ORDER BY similarity DESC " +
                   "LIMIT :limit", nativeQuery = true)
    Object[] findSimilarJobEmbeddings(@Param("tenantId") UUID tenantId,
                                      @Param("embedding") float[] embedding,
                                      @Param("threshold") double threshold,
                                      @Param("limit") int limit);

    void deleteByJobId(UUID jobId);
}
