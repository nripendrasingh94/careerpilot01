package com.careeragent.audit.dto;

import lombok.Builder;
import lombok.Data;

import java.util.Map;

@Data
@Builder
public class AuditStatsResponse {

    private long totalLogsLast30Days;
    private Map<String, Long> actionCounts;
}
