package com.careeragent.application.dto;

import lombok.Data;

import java.time.LocalDate;

@Data
public class UpdateApplicationRequest {

    private String notes;
    private LocalDate followUpDate;
    private Boolean archived;
}
