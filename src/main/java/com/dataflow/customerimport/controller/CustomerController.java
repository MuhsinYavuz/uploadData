package com.dataflow.customerimport.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.dataflow.customerimport.dto.CustomerResponse;
import com.dataflow.customerimport.dto.PageResponse;
import com.dataflow.customerimport.service.ImportQueryService;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class CustomerController {

	private final ImportQueryService queryService;

	@GetMapping("/api/customers")
	public PageResponse<CustomerResponse> getCustomers(@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return queryService.getCustomers(page, size);
	}
}
