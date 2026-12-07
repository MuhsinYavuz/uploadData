package com.dataflow.customerimport.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.dataflow.customerimport.config.FileStorageProperties;
import com.dataflow.customerimport.exception.FileStorageException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileStorageService {

	private final FileStorageProperties properties;

	public String store(MultipartFile file, UUID jobUuid) {

		String storedFileName = jobUuid + ".csv";

		Path directory = getStorageDirectory();
		Path target = directory.resolve(storedFileName);

		Path temporaryFile = null;

		try {
			Files.createDirectories(directory);

			temporaryFile = Files.createTempFile(directory, jobUuid + "-", ".tmp");

			try (InputStream input = file.getInputStream()) {

				Files.copy(input, temporaryFile, StandardCopyOption.REPLACE_EXISTING);
			}

			Files.move(temporaryFile, target);

			log.info("CSV file stored. Job UUID: {}", jobUuid);

			return storedFileName;

		} catch (IOException e) {

			throw new FileStorageException("Failed to store the uploaded file.", e);

		} finally {

			deleteQuietly(temporaryFile);
		}
	}

	public void delete(UUID jobUuid) {

		Path target = getStorageDirectory().resolve(jobUuid + ".csv");

		deleteQuietly(target);
	}

	public Path getStorageDirectory() {

		return Path.of(properties.getUploadDir()).toAbsolutePath().normalize();
	}

	private void deleteQuietly(Path path) {

		if (path == null) {
			return;
		}

		try {
			Files.deleteIfExists(path);

		} catch (IOException e) {

			log.warn("Failed to clean up stored file.", e);
		}
	}
	
	public Path resolvePath(String storagePath) {

		Path directory = getStorageDirectory();

		Path resolvedPath = directory.resolve(storagePath).normalize();

		if (!resolvedPath.startsWith(directory)) {

			throw new IllegalArgumentException("Invalid storage path.");
		}

		return resolvedPath;
	}
	
}