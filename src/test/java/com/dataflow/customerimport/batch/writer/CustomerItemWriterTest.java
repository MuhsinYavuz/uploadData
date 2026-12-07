package com.dataflow.customerimport.batch.writer;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.batch.infrastructure.item.Chunk;

import com.dataflow.customerimport.dto.CustomerCsvRow;
import com.dataflow.customerimport.dto.CustomerValidationResult;
import com.dataflow.customerimport.dto.ImportErrorRecord;
import com.dataflow.customerimport.dto.ValidatedCustomer;
import com.dataflow.customerimport.enums.ImportErrorType;
import com.dataflow.customerimport.repository.CustomerBatchRepository;
import com.dataflow.customerimport.repository.ImportErrorBatchRepository;
import com.dataflow.customerimport.repository.ImportJobBatchRepository;

class CustomerItemWriterTest {

	private static final long JOB_ID = 42L;

	private final CustomerBatchRepository customerRepository = mock(CustomerBatchRepository.class);
	private final ImportErrorBatchRepository errorRepository = mock(ImportErrorBatchRepository.class);
	private final ImportJobBatchRepository jobRepository = mock(ImportJobBatchRepository.class);
	private final CustomerItemWriter writer = new CustomerItemWriter(JOB_ID, customerRepository, errorRepository,
			jobRepository);

	@Test
	void recordsValidationErrorsAndBothKindsOfDuplicates() {
		CustomerValidationResult first = validRow(2, "C-1", "10000000078");
		CustomerValidationResult repeatedCustomerId = validRow(3, "C-1", "20000000046");
		CustomerValidationResult databaseConflict = validRow(4, "C-2", "10000000078");
		String formatMessage = "Invalid column count";
		CustomerCsvRow malformed = new CustomerCsvRow(5, "C-3", null, null, null, null, null, null, null,
				formatMessage);
		CustomerCsvRow invalid = new CustomerCsvRow(6, "C-4", "Ada", "Kaya", "10000000079",
				"bad-email", "+905321234567", "1990-05-10", "2025-02-03T04:05:06Z");
		var candidates = List.of(first.customer(), databaseConflict.customer());
		when(customerRepository.insertCustomers(JOB_ID, candidates)).thenReturn(Set.of("C-1"));

		writer.write(new Chunk<>(List.of(first, repeatedCustomerId, databaseConflict,
				CustomerValidationResult.failure(malformed, List.of(formatMessage)),
				CustomerValidationResult.failure(invalid, List.of("National ID is invalid.", "Email format is invalid.")))));

		verify(customerRepository).insertCustomers(JOB_ID, candidates);
		verify(errorRepository).insertErrors(JOB_ID, List.of(
				duplicateError(3, "C-1"),
				new ImportErrorRecord(5, "C-3", ImportErrorType.INVALID_FORMAT, formatMessage),
				new ImportErrorRecord(6, "C-4", ImportErrorType.VALIDATION_ERROR,
						"National ID is invalid.; Email format is invalid."),
				duplicateError(4, "C-2")));
		verify(jobRepository).updateCounters(JOB_ID, 1, 2, 2);
	}

	private CustomerValidationResult validRow(long rowNumber, String customerId, String nationalId) {
		CustomerCsvRow row = new CustomerCsvRow(rowNumber, customerId, "Ada", "Kaya", nationalId,
				"ada@example.test", "+905321234567", "1990-05-10", "2025-02-03T04:05:06Z");
		ValidatedCustomer customer = new ValidatedCustomer(rowNumber, customerId, row.firstName(), row.lastName(),
				nationalId, row.email(), row.phone(), LocalDate.parse(row.birthDate()), Instant.parse(row.createdDate()));
		return CustomerValidationResult.success(row, customer);
	}

	private ImportErrorRecord duplicateError(long rowNumber, String customerId) {
		return new ImportErrorRecord(rowNumber, customerId, ImportErrorType.DUPLICATE_CUSTOMER,
				"Duplicate Customer ID or National ID.");
	}
}
