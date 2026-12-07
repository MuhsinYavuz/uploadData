package com.dataflow.customerimport.validation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;

import com.dataflow.customerimport.dto.CustomerCsvRow;
import com.dataflow.customerimport.dto.CustomerValidationResult;
import com.dataflow.customerimport.dto.ValidatedCustomer;

class CustomerValidatorTest {

	private final CustomerValidator validator = new CustomerValidator(new NationalIdValidator());

	@Test
	void trimsFieldsAndNormalizesPhoneAndDates() {
		CustomerCsvRow row = new CustomerCsvRow(2, " C-1 ", " Ada ", " Kaya ", " 10000000078 ",
				" ada@example.test ", " 0532 123 45 67 ", " 1990-05-10 ", " 2025-02-03T04:05:06Z ");

		CustomerValidationResult result = validator.validate(row);

		assertThat(result.isValid()).isTrue();
		assertThat(result.source()).isEqualTo(row);
		assertThat(result.customer()).isEqualTo(new ValidatedCustomer(2, "C-1", "Ada", "Kaya", "10000000078",
				"ada@example.test", "+905321234567", LocalDate.of(1990, 5, 10),
				Instant.parse("2025-02-03T04:05:06Z")));
	}

	@Test
	void reportsMissingAndInvalidFieldsTogether() {
		CustomerCsvRow row = new CustomerCsvRow(3, " ", null, "x".repeat(101), "10000000079",
				"not-an-email", "abc", "1990-02-30", "2025-02-03");

		CustomerValidationResult result = validator.validate(row);

		assertThat(result.isValid()).isFalse();
		assertThat(result.customer()).isNull();
		assertThat(result.errors()).containsExactlyInAnyOrder(
				"Customer ID is required.", "First Name is required.", "Last Name must not exceed 100 characters.",
				"National ID is invalid.", "Email format is invalid.", "Phone number is invalid.",
				"Birth Date must be in yyyy-MM-dd format.", "Created Date must be a valid ISO-8601 timestamp.");
	}

	@Test
	void rejectsFutureBirthDate() {
		String futureDate = LocalDate.now(ZoneId.of("Europe/Istanbul")).plusDays(2).toString();
		CustomerCsvRow row = new CustomerCsvRow(2, "C-1", "Ada", "Kaya", "10000000078",
				"ada@example.test", "+905321234567", futureDate, "2025-02-03T04:05:06Z");

		assertThat(validator.validate(row).errors()).containsExactly("Birth Date cannot be in the future.");
	}
}
