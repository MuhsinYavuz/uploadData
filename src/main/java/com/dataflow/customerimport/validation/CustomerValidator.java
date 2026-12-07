package com.dataflow.customerimport.validation;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.dataflow.customerimport.dto.CustomerCsvRow;
import com.dataflow.customerimport.dto.CustomerValidationResult;
import com.dataflow.customerimport.dto.ValidatedCustomer;
import com.google.i18n.phonenumbers.NumberParseException;
import com.google.i18n.phonenumbers.PhoneNumberUtil;
import com.google.i18n.phonenumbers.Phonenumber.PhoneNumber;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class CustomerValidator {

	private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@.]+(?:\\.[^\\s@.]+)+$");

	private static final PhoneNumberUtil PHONE_UTIL = PhoneNumberUtil.getInstance();

	private static final ZoneId BUSINESS_ZONE = ZoneId.of("Europe/Istanbul");

	private final NationalIdValidator nationalIdValidator;

	public CustomerValidationResult validate(CustomerCsvRow row) {

		List<String> errors = new ArrayList<>();

		validateRequired(row.customerId(), "Customer ID", 50, errors);

		validateRequired(row.firstName(), "First Name", 100, errors);

		validateRequired(row.lastName(), "Last Name", 100, errors);

		validateNationalId(row.nationalId(), errors);

		validateEmail(row.email(), errors);

		String phone = validatePhone(row.phone(), errors);

		LocalDate birthDate = validateBirthDate(row.birthDate(), errors);

		Instant createdDate = validateCreatedDate(row.createdDate(), errors);

		if (!errors.isEmpty()) {

			return CustomerValidationResult.failure(row, errors);
		}

		ValidatedCustomer customer = new ValidatedCustomer(row.rowNumber(), row.customerId().strip(),
				row.firstName().strip(), row.lastName().strip(), row.nationalId().strip(), row.email().strip(), phone,
				birthDate, createdDate);

		return CustomerValidationResult.success(row, customer);
	}

	private void validateRequired(String value, String field, int maxLength, List<String> errors) {

		if (value == null || value.isBlank()) {

			errors.add(field + " is required.");

		} else if (value.strip().length() > maxLength) {

			errors.add(field + " must not exceed " + maxLength + " characters.");
		}
	}

	private void validateNationalId(String value, List<String> errors) {

		if (value == null || value.isBlank()) {

			errors.add("National ID is required.");

		} else if (!nationalIdValidator.isValid(value.strip())) {

			errors.add("National ID is invalid.");
		}
	}

	private void validateEmail(String value, List<String> errors) {

		if (value == null || value.isBlank()) {

			errors.add("Email is required.");
			return;
		}

		String email = value.strip();

		if (email.length() > 254 || !EMAIL_PATTERN.matcher(email).matches()) {

			errors.add("Email format is invalid.");
		}
	}

	private String validatePhone(String value, List<String> errors) {

		if (value == null || value.isBlank()) {

			errors.add("Phone is required.");
			return null;
		}

		try {

			PhoneNumber phoneNumber = PHONE_UTIL.parse(value.strip(), "TR");

			if (phoneNumber.hasExtension() || !PHONE_UTIL.isValidNumber(phoneNumber)) {

				errors.add("Phone number is invalid.");
				return null;
			}

			return PHONE_UTIL.format(phoneNumber, PhoneNumberUtil.PhoneNumberFormat.E164);

		} catch (NumberParseException ex) {

			errors.add("Phone number is invalid.");
			return null;
		}
	}

	private LocalDate validateBirthDate(String value, List<String> errors) {

		if (value == null || value.isBlank()) {

			errors.add("Birth Date is required.");
			return null;
		}

		try {

			LocalDate date = LocalDate.parse(value.strip());

			if (date.isAfter(LocalDate.now(BUSINESS_ZONE))) {

				errors.add("Birth Date cannot be in the future.");

				return null;
			}

			return date;

		} catch (DateTimeParseException ex) {

			errors.add("Birth Date must be in yyyy-MM-dd format.");

			return null;
		}
	}

	private Instant validateCreatedDate(String value, List<String> errors) {

		if (value == null || value.isBlank()) {

			errors.add("Created Date is required.");
			return null;
		}

		try {

			return Instant.parse(value.strip());

		} catch (DateTimeParseException ex) {

			errors.add("Created Date must be a valid ISO-8601 timestamp.");

			return null;
		}
	}
}