package com.dataflow.customerimport.validation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class NationalIdValidatorTest {

	private final NationalIdValidator validator = new NationalIdValidator();

	@ParameterizedTest
	@ValueSource(strings = {"10000000078", "20000000046"})
	void acceptsNumbersWithValidCheckDigits(String nationalId) {
		assertThat(validator.isValid(nationalId)).isTrue();
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = {"00000000000", "1000000007", "100000000780", "1000000007X",
			"10000000068", "10000000079"})
	void rejectsInvalidFormatOrCheckDigits(String nationalId) {
		assertThat(validator.isValid(nationalId)).isFalse();
	}
}
