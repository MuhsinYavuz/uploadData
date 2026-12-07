package com.dataflow.customerimport.batch.reader;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import com.dataflow.customerimport.dto.CustomerCsvRow;
import com.dataflow.customerimport.exception.InvalidFileException;

public class CsvReader implements AutoCloseable {

	private static final int HEADER_SCAN_BYTES = 4096;
	private static final List<String> EXPECTED_HEADERS = List.of("Customer ID", "First Name", "Last Name",
			"National ID", "Email", "Phone", "Birth Date", "Created Date");

	private static final CSVFormat FORMAT = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true)
			.setIgnoreEmptyLines(false).setTrim(true).get();

	private final CSVParser parser;
	private final Iterator<CSVRecord> iterator;

	public CsvReader(Path filePath) throws IOException {

		this(Files.newBufferedReader(filePath, StandardCharsets.UTF_8));
	}

	public static void validateHeader(InputStream input) throws IOException {
		byte[] prefix = input.readNBytes(HEADER_SCAN_BYTES);
		int end = 0;
		while (end < prefix.length && prefix[end] != '\r' && prefix[end] != '\n') {
			end++;
		}
		String message = "CSV başlıkları geçersiz. İlk satır virgülle ayrılmış şu alanları içermeli: "
				+ String.join(", ", EXPECTED_HEADERS);
		if (end == HEADER_SCAN_BYTES) {
			throw new InvalidFileException(message);
		}
		try (CsvReader ignored = new CsvReader(new BufferedReader(new InputStreamReader(
				new ByteArrayInputStream(prefix, 0, end), StandardCharsets.UTF_8.newDecoder())))) {
			// The constructor parses and validates the header.
		} catch (IOException | IllegalArgumentException | InvalidFileException ex) {
			throw new InvalidFileException(message, ex);
		}
	}

	private CsvReader(BufferedReader reader) throws IOException {

		CSVParser openedParser = null;

		try {

			// UTF-8 BOM control
			reader.mark(1);

			if (reader.read() != 0xFEFF) {
				reader.reset();
			}

			openedParser = FORMAT.parse(reader);

			validateHeaders(openedParser);

		} catch (IOException | RuntimeException ex) {

			try {
				if (openedParser != null) {
					openedParser.close();
				} else {
					reader.close();
				}
			} catch (IOException closeEx) {
				ex.addSuppressed(closeEx);
			}

			throw ex;
		}

		this.parser = openedParser;
		this.iterator = parser.iterator();
	}

	private void validateHeaders(CSVParser parser) {

		if (!EXPECTED_HEADERS.equals(parser.getHeaderNames())) {

			throw new InvalidFileException("Invalid CSV header structure.");
		}
	}

	public CustomerCsvRow read() {

		long rowNumber = parser.getCurrentLineNumber() + 1;

		if (!iterator.hasNext()) {
			return null;
		}

		CSVRecord record = iterator.next();

		if (record.size() != EXPECTED_HEADERS.size()) {

			return new CustomerCsvRow(rowNumber, record.size() > 0 ? record.get(0) : null, null, null, null, null, null,
					null, null, "Invalid column count. Expected 8, found " + record.size());
			
		}

		return new CustomerCsvRow(rowNumber, record.get(0), record.get(1), record.get(2), record.get(3), record.get(4),
				record.get(5), record.get(6), record.get(7));
	}

	@Override
	public void close() throws IOException {
		parser.close();
	}
}
