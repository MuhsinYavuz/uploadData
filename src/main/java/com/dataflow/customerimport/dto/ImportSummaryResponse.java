package com.dataflow.customerimport.dto;

import java.util.UUID;

import com.dataflow.customerimport.enums.ImportJobStatus;

public record ImportSummaryResponse(UUID jobId, ImportJobStatus status, Long totalRecords, long processedRecords,
		long successRecords, long errorRecords, long duplicateRecords, Double progressPercentage, Double successRate,
		Long durationMillis) {
}