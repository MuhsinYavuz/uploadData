package com.dataflow.customerimport.batch.reader;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dataflow.customerimport.dto.CustomerCsvRow;
import com.dataflow.customerimport.exception.InvalidFileException;

class CsvReaderTest {

	private static final String HEADER = "Customer ID,First Name,Last Name,National ID,Email,Phone,Birth Date,Created Date\n";
	private static final String VALID_ROW = "C-1, Ada ,\"Kaya, Yilmaz\",10000000078,ada@example.test,"
			+ "+905321234567,1990-05-10,2025-02-03T04:05:06Z\n";

	@TempDir
	Path directory;

	@Test
	void readsUtf8BomQuotedFieldsAndEndOfFile() throws IOException {
		Path path = Files.writeString(directory.resolve("customers.csv"), "\uFEFF" + HEADER + VALID_ROW);

		try (CsvReader reader = new CsvReader(path)) {
			assertThat(reader.read()).isEqualTo(new CustomerCsvRow(2, "C-1", "Ada", "Kaya, Yilmaz",
					"10000000078", "ada@example.test", "+905321234567", "1990-05-10", "2025-02-03T04:05:06Z"));
			assertThat(reader.read()).isNull();
		}
	}

	@Test
	void rejectsIncorrectHeaderOrder() throws IOException {
		String wrongHeader = HEADER.replace("First Name,Last Name", "Last Name,First Name");
		Path path = Files.writeString(directory.resolve("customers.csv"), wrongHeader);

		assertThatThrownBy(() -> {
			try (CsvReader reader = new CsvReader(path)) {
				reader.read();
			}
		}).isInstanceOf(InvalidFileException.class).hasMessage("Invalid CSV header structure.");
	}

	@Test
	void reportsWrongColumnCountAndContinuesReading() throws IOException {
		Path path = Files.writeString(directory.resolve("customers.csv"), HEADER + "SHORT,Ada\n" + VALID_ROW);

		try (CsvReader reader = new CsvReader(path)) {
			CustomerCsvRow malformed = reader.read();
			assertThat(malformed.rowNumber()).isEqualTo(2);
			assertThat(malformed.customerId()).isEqualTo("SHORT");
			assertThat(malformed.formatError()).isEqualTo("Invalid column count. Expected 8, found 2");
			assertThat(reader.read().rowNumber()).isEqualTo(3);
			assertThat(reader.read()).isNull();
		}
	}
}
