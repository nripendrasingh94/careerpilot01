package com.careeragent.audit.dto;

import com.careeragent.audit.entity.GdprDeletionRequest;
import lombok.Data;

@Data
public class CreateDeletionRequest {

    private GdprDeletionRequest.RequestType requestType;
    private String reason;
}
