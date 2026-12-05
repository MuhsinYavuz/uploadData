package com.dataflow.customerimport.dto;

import java.time.Instant;
import java.util.UUID;

import com.dataflow.customerimport.enums.ImportJobStatus;

public record ImportJobResponse(

    UUID jobId,
    String fileName,
    long fileSize,
    ImportJobStatus status,

    Long totalRecords,
    long processedRecords,
    long successRecords,
    long errorRecords,
    long duplicateRecords,

    Double progressPercentage,

    Instant uploadedAt,
    Instant startedAt,
    Instant completedAt,

    String failureReason

) {
}