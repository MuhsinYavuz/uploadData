package com.dataflow.customerimport.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import com.dataflow.customerimport.config.FileStorageProperties;
import com.dataflow.customerimport.exception.FileStorageException;

class FileStorageServiceTest {

	@TempDir
	Path directory;

	private FileStorageService storage;

	@BeforeEach
	void setUp() {
		FileStorageProperties properties = new FileStorageProperties();
		properties.setUploadDir(directory.resolve("uploads").toString());
		storage = new FileStorageService(properties);
	}

	@Test
	void storesFileUnderJobIdAndDeletesIt() {
		UUID jobId = UUID.randomUUID();
		String contents = "Customer ID\nC-1\n";
		MockMultipartFile file = new MockMultipartFile("file", "customers.csv", "text/csv",
				contents.getBytes(StandardCharsets.UTF_8));

		String name = storage.store(file, jobId);

		assertThat(name).isEqualTo(jobId + ".csv");
		Path storedFile = storage.resolvePath(name);
		assertThat(storedFile).hasContent(contents);
		assertThat(storage.getStorageDirectory()).isDirectoryContaining(path -> path.equals(storedFile));

		storage.delete(jobId);

		assertThat(storage.getStorageDirectory()).isEmptyDirectory();
	}

	@Test
	void removesTemporaryFileWhenUploadCannotBeRead() throws IOException {
		MultipartFile file = mock(MultipartFile.class);
		when(file.getInputStream()).thenThrow(new IOException("Read failed"));

		assertThatThrownBy(() -> storage.store(file, UUID.randomUUID()))
				.isInstanceOf(FileStorageException.class).hasCauseInstanceOf(IOException.class);
		assertThat(storage.getStorageDirectory()).isEmptyDirectory();
	}

	@Test
	void rejectsPathOutsideUploadDirectory() {
		assertThatThrownBy(() -> storage.resolvePath("../outside.csv"))
				.isInstanceOf(IllegalArgumentException.class);
	}
}
