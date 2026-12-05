package com.dataflow.customerimport.dto;

public record CustomerCsvRow(

    long rowNumber,
    String customerId,
    String firstName,
    String lastName,
    String nationalId,
    String email,
    String phone,
    String birthDate,
    String createdDate

) {

    @Override
    public String toString() {
        return "CustomerCsvRow[rowNumber=" + rowNumber + "]";
    }
}