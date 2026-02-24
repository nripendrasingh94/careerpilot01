package com.careeragent.audit.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Data
@Builder
public class DataExportResponse {

    private UUID userId;
    private LocalDateTime exportedAt;
    private Map<String, Object> data;
}
