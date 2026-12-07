package com.dataflow.customerimport.validation;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import com.dataflow.customerimport.batch.reader.CsvReader;
import com.dataflow.customerimport.config.FileStorageProperties;
import com.dataflow.customerimport.exception.FileStorageException;
import com.dataflow.customerimport.exception.InvalidFileException;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class FileValidator {

	private final FileStorageProperties properties;

	public String validate(MultipartFile file) {

		if (file == null || file.isEmpty()) {
			throw new InvalidFileException("Uploaded file cannot be empty.");
		}

		if (file.getSize() > properties.getMaxFileSize().toBytes()) {

			throw new InvalidFileException("File exceeds the maximum allowed size.");
		}

		String fileName = file.getOriginalFilename();

		if (fileName == null || fileName.isBlank()) {
			throw new InvalidFileException("File name cannot be empty.");
		}

		fileName = fileName.replace('\\', '/');

		fileName = fileName.substring(fileName.lastIndexOf('/') + 1).strip();

		if (fileName.length() > 255 || fileName.chars().anyMatch(Character::isISOControl)) {

			throw new InvalidFileException("Invalid file name.");
		}

		if (fileName.length() <= 4 || !fileName.toLowerCase(Locale.ROOT).endsWith(".csv")) {

			throw new InvalidFileException("Only CSV files are supported.");
		}

		try (InputStream input = file.getInputStream()) {
			CsvReader.validateHeader(input);
		} catch (IOException ex) {
			throw new FileStorageException("Could not read the uploaded file.", ex);
		}

		return fileName;
	}
}
