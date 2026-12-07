package com.dataflow.customerimport.dto;

import com.dataflow.customerimport.enums.ImportErrorType;

public record ImportErrorRecord(long rowNumber, String customerId, ImportErrorType errorType, String errorMessage) {
}