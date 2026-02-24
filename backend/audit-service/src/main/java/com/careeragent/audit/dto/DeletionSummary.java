package com.careeragent.audit.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
@Builder
public class DeletionSummary {

    private List<String> affectedEntities;
    private Map<String, Integer> deletedCounts;
    private Map<String, String> errors;
    private boolean success;
}
