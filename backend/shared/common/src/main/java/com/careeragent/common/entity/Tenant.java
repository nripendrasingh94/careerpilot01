package com.careeragent.common.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "tenants")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Tenant extends BaseEntity {

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "type", nullable = false)
    private TenantType type;

    @Column(name = "settings", columnDefinition = "jsonb")
    private String settings;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    public enum TenantType {
        INDIVIDUAL,
        ORGANIZATION,
        PLACEMENT_AGENCY,
        COLLEGE
    }
}
