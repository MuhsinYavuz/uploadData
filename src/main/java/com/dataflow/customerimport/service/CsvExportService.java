package com.dataflow.customerimport.service;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.dataflow.customerimport.entity.ImportJob;
import com.dataflow.customerimport.exception.ResourceNotFoundException;
import com.dataflow.customerimport.repository.ImportJobRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CsvExportService {

	private final JdbcTemplate jdbcTemplate;
	private final ImportJobRepository importJobRepository;

	@Transactional(readOnly = true)
	public void exportCustomers(UUID jobId, OutputStream outputStream) throws IOException {

		long importJobId = findJob(jobId).getId();

		String sql = """
				SELECT customer_id, first_name, last_name,
				       national_id, email, phone,
				       birth_date, created_date
				FROM customers
				WHERE import_job_id = ?
				ORDER BY id
				""";

		String[] headers = { "Customer ID", "First Name", "Last Name", "National ID", "Email", "Phone", "Birth Date",
				"Created Date" };

		export(sql, importJobId, headers, outputStream);
	}

	@Transactional(readOnly = true)
	public void exportErrors(UUID jobId, OutputStream outputStream) throws IOException {

		long importJobId = findJob(jobId).getId();

		String sql = """
				SELECT row_number, customer_id,
				       error_type, error_message, created_at
				FROM import_errors
				WHERE import_job_id = ?
				ORDER BY row_number
				""";

		String[] headers = { "Row Number", "Customer ID", "Error Type", "Error Message", "Created At" };

		export(sql, importJobId, headers, outputStream);
	}

	private void export(String sql, long importJobId, String[] headers, OutputStream outputStream) throws IOException {

		OutputStreamWriter writer = new OutputStreamWriter(outputStream, StandardCharsets.UTF_8);

		// UTF-8 BOM: Excel karakter desteği
		writer.write('\uFEFF');

		CSVFormat format = CSVFormat.DEFAULT.builder().setHeader(headers).get();

		try (CSVPrinter printer = new CSVPrinter(writer, format)) {

			jdbcTemplate.query(

					con -> {

						var ps = con.prepareStatement(sql);

						ps.setLong(1, importJobId);
						ps.setFetchSize(1000);

						return ps;
					},

					rs -> {

						try {

							for (int i = 1; i <= headers.length; i++) {

								printer.print(sanitize(rs.getString(i)));
							}

							printer.println();

						} catch (IOException ex) {

							throw new java.io.UncheckedIOException(ex);
						}
					});

			printer.flush();

		} catch (java.io.UncheckedIOException ex) {

			throw ex.getCause();
		}
	}

	private String sanitize(String value) {

		if (value == null) {
			return "";
		}

		String trimmed = value.stripLeading();

		if (!trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0)) >= 0) {

			return "'" + value;
		}

		return value;
	}

	private ImportJob findJob(UUID jobId) {

		return importJobRepository.findByJobUuid(jobId)
				.orElseThrow(() -> new ResourceNotFoundException("Import job not found: " + jobId));
	}
}