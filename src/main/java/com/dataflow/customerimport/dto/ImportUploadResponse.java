package com.dataflow.customerimport.dto;

import java.time.Instant;
import java.util.UUID;

import com.dataflow.customerimport.enums.ImportJobStatus;

public record ImportUploadResponse(

    UUID jobId,
    String fileName,
    long fileSize,
    ImportJobStatus status,
    Instant uploadedAt

) {
}