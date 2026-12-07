package com.dataflow.customerimport.repository;

import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.dataflow.customerimport.dto.ImportErrorRecord;

import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class ImportErrorBatchRepository {

	private final JdbcTemplate jdbcTemplate;

	private static final String INSERT_SQL = """
			INSERT INTO import_errors (
			    import_job_id,
			    row_number,
			    customer_id,
			    error_type,
			    error_message
			)
			VALUES (?, ?, ?, ?, ?)
			""";

	public void insertErrors(long importJobId, List<ImportErrorRecord> errors) {

		if (errors.isEmpty()) {
			return;
		}

		jdbcTemplate.batchUpdate(INSERT_SQL, errors, 1000, (ps, error) -> {

			ps.setLong(1, importJobId);
			ps.setLong(2, error.rowNumber());
			ps.setString(3, error.customerId());
			ps.setString(4, error.errorType().name());
			ps.setString(5, error.errorMessage());
		});
	}
}