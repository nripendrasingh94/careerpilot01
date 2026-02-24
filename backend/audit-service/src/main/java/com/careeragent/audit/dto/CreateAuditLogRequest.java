package com.careeragent.audit.dto;

import com.careeragent.audit.entity.AuditLog;
import lombok.Builder;
import lombok.Data;

import java.util.Map;
import java.util.UUID;

@Data
@Builder
public class CreateAuditLogRequest {

    private UUID tenantId;
    private UUID userId;
    private String action;
    private String resourceType;
    private String resourceId;
    private AuditLog.ActionType actionType;
    private Map<String, Object> oldValues;
    private Map<String, Object> newValues;
    private String ipAddress;
    private String userAgent;
    private String sessionId;
    private Map<String, Object> metadata;
    private Boolean success;
    private String errorMessage;
    private Boolean gdprRelevant;
    private String dataSubjectType;
}
