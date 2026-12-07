package com.dataflow.customerimport.repository;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.dataflow.customerimport.dto.ValidatedCustomer;

import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class CustomerBatchRepository {

	private final JdbcTemplate jdbcTemplate;

	public Set<String> insertCustomers(long importJobId, List<ValidatedCustomer> customers) {

		if (customers.isEmpty()) {
			return Set.of();
		}

		String placeholders = String.join(",", Collections.nCopies(customers.size(), "(?, ?, ?, ?, ?, ?, ?, ?, ?)"));

		String sql = """
				INSERT INTO customers (
				    customer_id,
				    first_name,
				    last_name,
				    national_id,
				    email,
				    phone,
				    birth_date,
				    created_date,
				    import_job_id
				)
				VALUES
				""" + placeholders + """

				ON CONFLICT DO NOTHING
				RETURNING customer_id
				""";

		List<Object> parameters = new ArrayList<>();

		for (ValidatedCustomer customer : customers) {

			parameters.add(customer.customerId());
			parameters.add(customer.firstName());
			parameters.add(customer.lastName());
			parameters.add(customer.nationalId());
			parameters.add(customer.email());
			parameters.add(customer.phone());
			parameters.add(customer.birthDate());

			parameters.add(Timestamp.from(customer.createdDate()));

			parameters.add(importJobId);
		}

		List<String> insertedIds = jdbcTemplate.query(sql, (rs, rowNum) -> rs.getString("customer_id"),
				parameters.toArray());

		return new HashSet<>(insertedIds);
	}
}