package com.dataflow.customerimport.batch.processor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.dataflow.customerimport.dto.CustomerCsvRow;
import com.dataflow.customerimport.dto.CustomerValidationResult;
import com.dataflow.customerimport.validation.CustomerValidator;

class CustomerItemProcessorTest {

	private final CustomerValidator validator = mock(CustomerValidator.class);
	private final CustomerItemProcessor processor = new CustomerItemProcessor(validator);

	@Test
	void returnsFormatErrorWithoutValidatingFields() {
		String error = "Invalid column count. Expected 8, found 2";
		CustomerCsvRow row = new CustomerCsvRow(2, "C-1", null, null, null, null, null, null, null, error);

		assertThat(processor.process(row)).isEqualTo(CustomerValidationResult.failure(row, List.of(error)));
		verifyNoInteractions(validator);
	}

	@Test
	void returnsValidatorResultForWellFormedRow() {
		CustomerCsvRow row = new CustomerCsvRow(2, "C-1", "Ada", "Kaya", "10000000078",
				"invalid-email", "+905321234567", "1990-05-10", "2025-02-03T04:05:06Z");
		CustomerValidationResult result = CustomerValidationResult.failure(row, List.of("Email format is invalid."));
		when(validator.validate(row)).thenReturn(result);

		assertThat(processor.process(row)).isSameAs(result);
		verify(validator).validate(row);
	}
}
