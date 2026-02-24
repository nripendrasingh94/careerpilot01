package com.careeragent.application.dto;

import com.careeragent.application.entity.Application;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpdateStatusRequest {

    @NotNull(message = "New status is required")
    private Application.ApplicationStatus newStatus;

    private String notes;
}
