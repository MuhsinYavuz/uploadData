package com.dataflow.customerimport.entity;

import java.time.Instant;
import java.util.UUID;

import com.dataflow.customerimport.enums.ImportJobStatus;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "import_jobs")
public class ImportJob {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_uuid", nullable = false, unique = true)
    private UUID jobUuid;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(name = "storage_path", nullable = false, columnDefinition = "TEXT")
    private String storagePath;

    @Column(name = "file_size", nullable = false)
    private Long fileSize;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private ImportJobStatus status = ImportJobStatus.PENDING;

    @Column(name = "total_records")
    private Long totalRecords;

    @Column(name = "processed_records", nullable = false)
    private long processedRecords;

    @Column(name = "success_records", nullable = false)
    private long successRecords;

    @Column(name = "error_records", nullable = false)
    private long errorRecords;

    @Column(name = "duplicate_records", nullable = false)
    private long duplicateRecords;

    @Column(name = "uploaded_at", nullable = false, updatable = false)
    private Instant uploadedAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    public ImportJob(UUID jobUuid, String fileName,
                     String storagePath, Long fileSize) {

        this.jobUuid = jobUuid;
        this.fileName = fileName;
        this.storagePath = storagePath;
        this.fileSize = fileSize;
        this.status = ImportJobStatus.PENDING;
        this.uploadedAt = Instant.now();
    }
}