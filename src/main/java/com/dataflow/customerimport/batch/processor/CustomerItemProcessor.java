package com.dataflow.customerimport.batch.processor;

import java.util.List;

import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Component;

import com.dataflow.customerimport.dto.CustomerCsvRow;
import com.dataflow.customerimport.dto.CustomerValidationResult;
import com.dataflow.customerimport.validation.CustomerValidator;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class CustomerItemProcessor implements ItemProcessor<CustomerCsvRow, CustomerValidationResult> {

	private final CustomerValidator customerValidator;

	@Override
	public CustomerValidationResult process(CustomerCsvRow item) {

		if (item.formatError() != null) {

			return CustomerValidationResult.failure(item, List.of(item.formatError()));
		}

		return customerValidator.validate(item);
	}
}