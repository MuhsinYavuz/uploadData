package com.dataflow.customerimport.batch.reader;

import java.io.IOException;
import java.nio.file.Path;

import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.batch.infrastructure.item.ItemStreamException;
import org.springframework.batch.infrastructure.item.ItemStreamReader;

import com.dataflow.customerimport.dto.CustomerCsvRow;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class CustomerItemReader implements ItemStreamReader<CustomerCsvRow> {

	private static final String READ_COUNT_KEY = "customer.reader.read.count";

	private final Path filePath;

	private CsvReader csvReader;

	private long readCount;

	@Override
	public void open(ExecutionContext executionContext) {

		try {

			csvReader = new CsvReader(filePath);

			readCount = executionContext.getLong(READ_COUNT_KEY, 0L);

			for (long i = 0; i < readCount; i++) {

				if (csvReader.read() == null) {

					throw new IllegalStateException("CSV checkpoint exceeds file length.");
				}
			}

		} catch (IOException | RuntimeException ex) {

			close();

			throw new ItemStreamException("CSV reader could not be opened.", ex);
		}
	}

	@Override
	public CustomerCsvRow read() {

		CustomerCsvRow row = csvReader.read();

		if (row != null) {
			readCount++;
		}

		return row;
	}

	@Override
	public void update(ExecutionContext executionContext) {

		executionContext.putLong(READ_COUNT_KEY, readCount);
	}

	@Override
	public void close() {

		if (csvReader == null) {
			return;
		}

		try {

			csvReader.close();

		} catch (IOException ex) {

			throw new ItemStreamException("CSV reader could not be closed.", ex);

		} finally {

			csvReader = null;
		}
	}
}