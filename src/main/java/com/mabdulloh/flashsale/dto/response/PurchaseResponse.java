package com.mabdulloh.flashsale.dto.response;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import com.mabdulloh.flashsale.enums.PurchaseStatus;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record PurchaseResponse(String message, PurchaseStatus status) {}