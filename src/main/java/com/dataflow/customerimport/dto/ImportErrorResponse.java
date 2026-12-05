package com.dataflow.customerimport.dto;

import java.time.Instant;
import java.util.Map;

import com.dataflow.customerimport.enums.ImportErrorType;

public record ImportErrorResponse(

    long rowNumber,
    String customerId,
    ImportErrorType errorType,
    String errorMessage,
    Map<String, Object> rawData,
    Instant createdAt

) {
}