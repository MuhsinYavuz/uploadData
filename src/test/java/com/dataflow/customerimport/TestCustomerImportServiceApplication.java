package com.dataflow.customerimport;

import org.springframework.boot.SpringApplication;

public class TestCustomerImportServiceApplication {

	public static void main(String[] args) {
		SpringApplication.from(CustomerImportServiceApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
