package com.dataflow.customerimport.service;

import java.io.IOException;
import java.nio.file.Path;

import org.springframework.stereotype.Service;

import com.dataflow.customerimport.batch.reader.CsvReader;
import com.dataflow.customerimport.exception.InvalidFileException;

@Service
public class CsvReaderService {

	public CsvReader open(Path filePath) throws IOException {

		return new CsvReader(filePath);
	}

	public long countRecords(Path filePath) throws IOException {

		long count = 0;

		try (CsvReader reader = open(filePath)) {

			while (reader.read() != null) {
				count++;
			}
		}

		if (count == 0) {

			throw new InvalidFileException("CSV file contains no data records.");
		}

		return count;
	}
}