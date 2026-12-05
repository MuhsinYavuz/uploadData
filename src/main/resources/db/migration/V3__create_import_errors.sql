CREATE TABLE import_errors (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    import_job_id BIGINT NOT NULL,
    row_number BIGINT NOT NULL,
    customer_id TEXT,
    error_type VARCHAR(50) NOT NULL,
    error_message TEXT NOT NULL,
    raw_data JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_import_errors_job
        FOREIGN KEY (import_job_id)
        REFERENCES import_jobs(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_import_errors_row_number
        CHECK (row_number > 0),

    CONSTRAINT uq_import_errors_job_row
        UNIQUE (import_job_id, row_number),

    CONSTRAINT chk_import_errors_type
        CHECK (error_type IN (
            'VALIDATION_ERROR',
            'INVALID_FORMAT',
            'DUPLICATE_CUSTOMER'
        ))
);