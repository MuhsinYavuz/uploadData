package com.dataflow.customerimport.mapper;

import org.springframework.stereotype.Component;

import com.dataflow.customerimport.dto.ImportJobResponse;
import com.dataflow.customerimport.dto.ImportUploadResponse;
import com.dataflow.customerimport.entity.ImportJob;

@Component
public class ImportJobMapper {

    public ImportUploadResponse toUploadResponse(ImportJob job) {

        return new ImportUploadResponse(
            job.getJobUuid(),
            job.getFileName(),
            job.getFileSize(),
            job.getStatus(),
            job.getUploadedAt()
        );
    }

    public ImportJobResponse toResponse(ImportJob job) {

        return new ImportJobResponse(
            job.getJobUuid(),
            job.getFileName(),
            job.getFileSize(),
            job.getStatus(),
            job.getTotalRecords(),
            job.getProcessedRecords(),
            job.getSuccessRecords(),
            job.getErrorRecords(),
            job.getDuplicateRecords(),
            calculateProgress(job),
            job.getUploadedAt(),
            job.getStartedAt(),
            job.getCompletedAt(),
            job.getFailureReason()
        );
    }

    private Double calculateProgress(ImportJob job) {

        Long total = job.getTotalRecords();

        if (total == null || total <= 0) {
            return null;
        }

        double progress =
            job.getProcessedRecords() * 100.0 / total;

        return Math.min(100.0,
            Math.round(progress * 100.0) / 100.0);
    }
}