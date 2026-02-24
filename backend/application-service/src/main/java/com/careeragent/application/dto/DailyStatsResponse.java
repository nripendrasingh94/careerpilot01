package com.careeragent.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DailyStatsResponse {

    private long totalToday;
    private long linkedInToday;
    private long naukriToday;
    private long dailyLimit;
    private long remainingToday;
}
