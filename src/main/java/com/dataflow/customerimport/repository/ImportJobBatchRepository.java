package com.dataflow.customerimport.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class ImportJobBatchRepository {

	private final JdbcTemplate jdbcTemplate;

	public void updateCounters(long importJobId, long success, long errors, long duplicates) {

		String sql = """
				UPDATE import_jobs
				SET processed_records = processed_records + ?,
				    success_records = success_records + ?,
				    error_records = error_records + ?,
				    duplicate_records = duplicate_records + ?
				WHERE id = ?
				  AND status = 'PROCESSING'
				""";

		int updated = jdbcTemplate.update(sql, success + errors + duplicates, success, errors, duplicates, importJobId);

		if (updated != 1) {

			throw new IllegalStateException("Import job counter update failed.");
		}
	}

	public boolean markProcessing(long importJobId) {

		String sql = """
				UPDATE import_jobs
				SET status = 'PROCESSING',
				    started_at = CURRENT_TIMESTAMP,
				    failure_reason = NULL
				WHERE id = ?
				  AND status = 'PENDING'
				""";

		return jdbcTemplate.update(sql, importJobId) == 1;
	}

	public void updateTotalRecords(long importJobId, long totalRecords) {

		String sql = """
				UPDATE import_jobs
				SET total_records = ?
				WHERE id = ?
				  AND status = 'PROCESSING'
				""";

		if (jdbcTemplate.update(sql, totalRecords, importJobId) != 1) {
			throw new IllegalStateException("Import job total could not be updated.");
		}
	}

	public void markFailedIfPending(long importJobId, String reason) {
		jdbcTemplate.update("""
				UPDATE import_jobs
				SET status = 'FAILED', completed_at = CURRENT_TIMESTAMP, failure_reason = ?
				WHERE id = ? AND status = 'PENDING'
				""", reason, importJobId);
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public Optional<UUID> markFinished(long importJobId, boolean completed, String failureReason) {
		String sql = """
				WITH finished AS (
				    UPDATE import_jobs
				    SET status = CASE
				            WHEN NOT ? OR total_records IS DISTINCT FROM processed_records OR success_records = 0
				                THEN 'FAILED'
				            WHEN error_records > 0 OR duplicate_records > 0 THEN 'PARTIALLY_COMPLETED'
				            ELSE 'COMPLETED'
				        END,
				        completed_at = CURRENT_TIMESTAMP,
				        failure_reason = CASE
				            WHEN NOT ? THEN ?
				            WHEN total_records IS DISTINCT FROM processed_records
				                THEN 'Processed record count does not match the CSV.'
				            WHEN success_records = 0 THEN 'No customer records were imported.'
				            ELSE NULL
				        END
				    WHERE id = ? AND status = 'PROCESSING'
				    RETURNING job_uuid, status
				)
				SELECT job_uuid FROM finished WHERE status IN ('COMPLETED', 'PARTIALLY_COMPLETED')
				""";

		return jdbcTemplate.query(sql, (rs, rowNum) -> rs.getObject("job_uuid", UUID.class),
				completed, completed, failureReason, importJobId).stream().findFirst();
	}
}
