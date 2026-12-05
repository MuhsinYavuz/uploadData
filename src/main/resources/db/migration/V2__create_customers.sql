CREATE TABLE customers (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id VARCHAR(50) NOT NULL,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    national_id VARCHAR(11) NOT NULL,
    email VARCHAR(254) NOT NULL,
    phone VARCHAR(16) NOT NULL,
    birth_date DATE NOT NULL,
    created_date TIMESTAMPTZ NOT NULL,
    import_job_id BIGINT NOT NULL,
    imported_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_customers_customer_id
        UNIQUE (customer_id),

    CONSTRAINT uq_customers_national_id
        UNIQUE (national_id),

    CONSTRAINT chk_customers_national_id
        CHECK (national_id ~ '^[1-9][0-9]{10}$'),

    CONSTRAINT fk_customers_import_job
        FOREIGN KEY (import_job_id)
        REFERENCES import_jobs(id)
        ON DELETE RESTRICT
);

CREATE INDEX idx_customers_import_job_id
    ON customers(import_job_id);