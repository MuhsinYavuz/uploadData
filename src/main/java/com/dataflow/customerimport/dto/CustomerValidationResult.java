package com.dataflow.customerimport.dto;

import java.util.List;

public record CustomerValidationResult(CustomerCsvRow source, ValidatedCustomer customer, List<String> errors) {

	public CustomerValidationResult {
		errors = List.copyOf(errors);
	}

	public boolean isValid() {
		return customer != null && errors.isEmpty();
	}

	public static CustomerValidationResult success(CustomerCsvRow source, ValidatedCustomer customer) {

		return new CustomerValidationResult(source, customer, List.of());
	}

	public static CustomerValidationResult failure(CustomerCsvRow source, List<String> errors) {

		return new CustomerValidationResult(source, null, errors);
	}
}