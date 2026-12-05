package com.dataflow.customerimport.mapper;

import org.springframework.stereotype.Component;

import com.dataflow.customerimport.dto.CustomerResponse;
import com.dataflow.customerimport.entity.Customer;

@Component
public class CustomerMapper {

	public CustomerResponse toResponse(Customer customer) {

		return new CustomerResponse(customer.getCustomerId(), customer.getFirstName(), customer.getLastName(),
				maskNationalId(customer.getNationalId()), maskEmail(customer.getEmail()),
				maskPhone(customer.getPhone()), customer.getBirthDate(), customer.getCreatedDate(),
				customer.getImportedAt());
	}

	private String maskNationalId(String value) {

		if (value == null || value.length() != 11) {
			return null;
		}

		return "*********" + value.substring(9);
	}

	private String maskEmail(String value) {

		if (value == null || !value.contains("@")) {
			return null;
		}

		int index = value.indexOf('@');

		if (index < 1) {
			return null;
		}

		return value.substring(0, 1) + "***" + value.substring(index);
	}

	private String maskPhone(String value) {

		if (value == null || value.length() < 4) {
			return null;
		}

		return "*".repeat(value.length() - 4) + value.substring(value.length() - 4);
	}
}