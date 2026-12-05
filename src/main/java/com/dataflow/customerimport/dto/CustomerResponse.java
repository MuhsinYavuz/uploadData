package com.dataflow.customerimport.dto;

import java.time.Instant;
import java.time.LocalDate;

public record CustomerResponse(

    String customerId,
    String firstName,
    String lastName,
    String nationalId,
    String email,
    String phone,
    LocalDate birthDate,
    Instant createdDate,
    Instant importedAt

) {
}