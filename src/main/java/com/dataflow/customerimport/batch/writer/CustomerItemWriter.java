package com.dataflow.customerimport.batch.writer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.batch.infrastructure.item.ItemWriter;

import com.dataflow.customerimport.dto.CustomerCsvRow;
import com.dataflow.customerimport.dto.CustomerValidationResult;
import com.dataflow.customerimport.dto.ImportErrorRecord;
import com.dataflow.customerimport.dto.ValidatedCustomer;
import com.dataflow.customerimport.enums.ImportErrorType;
import com.dataflow.customerimport.repository.CustomerBatchRepository;
import com.dataflow.customerimport.repository.ImportErrorBatchRepository;
import com.dataflow.customerimport.repository.ImportJobBatchRepository;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class CustomerItemWriter implements ItemWriter<CustomerValidationResult> {

	private final long importJobId;

	private final CustomerBatchRepository customerRepository;
	private final ImportErrorBatchRepository errorRepository;
	private final ImportJobBatchRepository jobRepository;

	@Override
	public void write(Chunk<? extends CustomerValidationResult> chunk) {

		List<ValidatedCustomer> validCustomers = new ArrayList<>();

		List<ImportErrorRecord> errors = new ArrayList<>();

		Set<String> customerIds = new HashSet<>();

		long validationErrors = 0;
		long duplicates = 0;

		for (CustomerValidationResult result : chunk) {

			CustomerCsvRow source = result.source();

			if (!result.isValid()) {

				ImportErrorType errorType = source.formatError() != null ? ImportErrorType.INVALID_FORMAT
						: ImportErrorType.VALIDATION_ERROR;

				errors.add(new ImportErrorRecord(source.rowNumber(), source.customerId(), errorType,
						String.join("; ", result.errors())));

				validationErrors++;
				continue;
			}

			ValidatedCustomer customer = result.customer();

			if (!customerIds.add(customer.customerId())) {

				errors.add(duplicateError(customer));

				duplicates++;
				continue;
			}

			validCustomers.add(customer);
		}

		Set<String> insertedIds = customerRepository.insertCustomers(importJobId, validCustomers);

		for (ValidatedCustomer customer : validCustomers) {

			if (!insertedIds.contains(customer.customerId())) {

				errors.add(duplicateError(customer));

				duplicates++;
			}
		}

		errorRepository.insertErrors(importJobId, errors);

		jobRepository.updateCounters(importJobId, insertedIds.size(), validationErrors, duplicates);
	}

	private ImportErrorRecord duplicateError(ValidatedCustomer customer) {

		return new ImportErrorRecord(customer.rowNumber(), customer.customerId(), ImportErrorType.DUPLICATE_CUSTOMER,
				"Duplicate Customer ID or National ID.");
	}
}