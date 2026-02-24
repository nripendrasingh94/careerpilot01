package com.careeragent.matching.entity;

import com.careeragent.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "job_embeddings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class JobEmbedding extends BaseEntity {

    @Column(name = "job_id", nullable = false)
    private UUID jobId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "model", nullable = false)
    private String model;

    @Column(name = "embedding", columnDefinition = "vector(1536)")
    private float[] embedding;

    @Column(name = "dimensions", nullable = false)
    private Integer dimensions = 1536;
}
