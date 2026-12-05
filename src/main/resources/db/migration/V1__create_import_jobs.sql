CREATE TABLE import_jobs (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    job_uuid UUID NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    storage_path TEXT NOT NULL,
    file_size BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',

    total_records BIGINT,
    processed_records BIGINT NOT NULL DEFAULT 0,
    success_records BIGINT NOT NULL DEFAULT 0,
    error_records BIGINT NOT NULL DEFAULT 0,
    duplicate_records BIGINT NOT NULL DEFAULT 0,

    uploaded_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    failure_reason TEXT,

    CONSTRAINT uq_import_jobs_uuid
        UNIQUE (job_uuid),

    CONSTRAINT chk_import_jobs_file_size
        CHECK (file_size > 0),

    CONSTRAINT chk_import_jobs_status
        CHECK (status IN (
            'PENDING',
            'PROCESSING',
            'COMPLETED',
            'PARTIALLY_COMPLETED',
            'FAILED'
        )),

    CONSTRAINT chk_import_jobs_counters
        CHECK (
            (total_records IS NULL OR total_records >= 0)
            AND processed_records >= 0
            AND success_records >= 0
            AND error_records >= 0
            AND duplicate_records >= 0
        ),

    CONSTRAINT chk_import_jobs_processed
        CHECK (
            processed_records =
                success_records +
                error_records +
                duplicate_records
        ),

    CONSTRAINT chk_import_jobs_total
        CHECK (
            total_records IS NULL
            OR processed_records <= total_records
        ),

    CONSTRAINT chk_import_jobs_dates
        CHECK (
            (started_at IS NULL OR started_at >= uploaded_at)
            AND
            (completed_at IS NULL OR completed_at >= uploaded_at)
            AND
            (completed_at IS NULL OR started_at IS NULL
                OR completed_at >= started_at)
        )
);

CREATE INDEX idx_import_jobs_uploaded_at
    ON import_jobs(uploaded_at DESC, id DESC);

CREATE INDEX idx_import_jobs_pending
    ON import_jobs(uploaded_at, id)
    WHERE status = 'PENDING';