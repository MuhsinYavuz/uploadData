package com.dataflow.customerimport.dto;


public record CustomerCsvRow(long rowNumber, String customerId, String firstName, String lastName, String nationalId,
		String email, String phone, String birthDate, String createdDate, String formatError) {

	
	public CustomerCsvRow(long rowNumber, String customerId, String firstName, String lastName, String nationalId,
			String email, String phone, String birthDate, String createdDate) {
		

		this(rowNumber, customerId, firstName, lastName, nationalId, email, phone, birthDate, createdDate, null);
	}

	@Override
	public String toString() {
		return "CustomerCsvRow[rowNumber=" + rowNumber + "]";
	}
}