package com.dataflow.customerimport.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import com.dataflow.customerimport.TestcontainersConfiguration;
import com.dataflow.customerimport.dto.ImportErrorResponse;
import com.dataflow.customerimport.dto.ImportJobResponse;
import com.dataflow.customerimport.enums.ImportErrorType;
import com.dataflow.customerimport.enums.ImportJobStatus;
import com.dataflow.customerimport.exception.InvalidFileException;
import com.dataflow.customerimport.repository.CustomerBatchRepository;
import com.dataflow.customerimport.repository.ImportJobBatchRepository;
import com.dataflow.customerimport.service.CsvExportService;
import com.dataflow.customerimport.service.FileStorageService;
import com.dataflow.customerimport.service.ImportJobService;
import com.dataflow.customerimport.service.ImportQueryService;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
		"app.batch.chunk-size=2",
		"app.batch.parallel-files=2"
})
class CustomerImportIntegrationTest {

	private static final String HEADER = "Customer ID,First Name,Last Name,National ID,Email,Phone,Birth Date,Created Date\n";

	@TempDir
	static Path uploadDirectory;

	@Autowired
	ImportJobService uploader;

	@Autowired
	ImportQueryService query;

	@Autowired
	CsvExportService exports;

	@MockitoSpyBean
	CustomerBatchRepository customerRepository;

	@MockitoSpyBean
	ImportJobBatchRepository jobRepository;

	@MockitoSpyBean
	FileStorageService storage;

	@DynamicPropertySource
	static void configureStorage(DynamicPropertyRegistry registry) {
		registry.add("app.storage.upload-dir", () -> uploadDirectory.toString());
	}

	@Test
	void persistsAndExportsResultsAndDeletesSourceOnlyAfterCommittingStatus() throws IOException {
		AtomicReference<ImportJobStatus> statusAtDeletion = new AtomicReference<>();
		AtomicBoolean sourcePresentAtDeletion = new AtomicBoolean();
		doAnswer(invocation -> {
			UUID id = invocation.getArgument(0);
			statusAtDeletion.set(query.getJob(id).status());
			sourcePresentAtDeletion.set(Files.exists(storedFile(id)));
			return invocation.callRealMethod();
		}).when(storage).delete(any(UUID.class));

		UUID jobId = upload(csvRow("MIXED-1", "10000000078")
				+ csvRow("MIXED-2", "10000000079")
				+ csvRow("MIXED-1", "20000000046")
				+ csvRow("MIXED-3", "10000000078")
				+ "MIXED-4,Ada\n");

		ImportJobResponse job = awaitFinished(jobId);

		assertThat(job.status()).isEqualTo(ImportJobStatus.PARTIALLY_COMPLETED);
		assertThat(job.totalRecords()).isEqualTo(5L);
		assertThat(job.processedRecords()).isEqualTo(5L);
		assertThat(job.successRecords()).isEqualTo(1L);
		assertThat(job.errorRecords()).isEqualTo(2L);
		assertThat(job.duplicateRecords()).isEqualTo(2L);
		assertThat(query.getCustomers(jobId, 0, 10).content()).singleElement()
				.satisfies(customer -> assertThat(customer.customerId()).isEqualTo("MIXED-1"));
		List<ImportErrorResponse> errors = query.getErrors(jobId, 0, 10).content();
		assertThat(errors).extracting(ImportErrorResponse::rowNumber).containsExactly(3L, 4L, 5L, 6L);
		assertThat(errors).extracting(ImportErrorResponse::errorType).containsExactly(
				ImportErrorType.VALIDATION_ERROR, ImportErrorType.DUPLICATE_CUSTOMER,
				ImportErrorType.DUPLICATE_CUSTOMER, ImportErrorType.INVALID_FORMAT);

		await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(storedFile(jobId)).doesNotExist());
		assertThat(statusAtDeletion.get()).isEqualTo(ImportJobStatus.PARTIALLY_COMPLETED);
		assertThat(sourcePresentAtDeletion.get()).isTrue();

		ByteArrayOutputStream customersCsv = new ByteArrayOutputStream();
		exports.exportCustomers(jobId, customersCsv);
		assertThat(customersCsv.toString(StandardCharsets.UTF_8))
				.startsWith("\uFEFF" + HEADER.stripTrailing() + "\r\n")
				.contains("MIXED-1,Ada,Kaya,10000000078")
				.doesNotContain("MIXED-2", "MIXED-3");

		ByteArrayOutputStream errorsCsv = new ByteArrayOutputStream();
		exports.exportErrors(jobId, errorsCsv);
		assertThat(errorsCsv.toString(StandardCharsets.UTF_8))
				.startsWith("\uFEFFRow Number,Customer ID,Error Type,Error Message,Created At\r\n")
				.contains("3,MIXED-2,VALIDATION_ERROR", "5,MIXED-3,DUPLICATE_CUSTOMER", "6,MIXED-4,INVALID_FORMAT");
	}

	@Test
	void insertsSharedNationalIdOnlyOnceWhenTwoJobsReachTheInsertTogether() {
		CyclicBarrier insertBarrier = new CyclicBarrier(2);
		doAnswer(invocation -> {
			insertBarrier.await(10, TimeUnit.SECONDS);
			return invocation.callRealMethod();
		}).when(customerRepository).insertCustomers(anyLong(), anyList());

		UUID firstId = upload(csvRow("PARALLEL-1", "30000000014"));
		UUID secondId = upload(csvRow("PARALLEL-2", "30000000014"));

		ImportJobResponse first = awaitFinished(firstId);
		ImportJobResponse second = awaitFinished(secondId);

		assertThat(List.of(first.status(), second.status()))
				.containsExactlyInAnyOrder(ImportJobStatus.COMPLETED, ImportJobStatus.FAILED);
		assertThat(List.of(first, second)).allSatisfy(job -> assertThat(job.processedRecords()).isEqualTo(1L));
		assertThat(first.successRecords() + second.successRecords()).isEqualTo(1L);
		assertThat(first.duplicateRecords() + second.duplicateRecords()).isEqualTo(1L);
		assertThat(query.getCustomers(firstId, 0, 10).totalElements()
				+ query.getCustomers(secondId, 0, 10).totalElements()).isEqualTo(1L);
		UUID duplicateJobId = first.duplicateRecords() == 1 ? firstId : secondId;
		assertThat(query.getErrors(duplicateJobId, 0, 10).content()).extracting(ImportErrorResponse::errorType)
				.containsExactly(ImportErrorType.DUPLICATE_CUSTOMER);
		UUID successfulJobId = first.status() == ImportJobStatus.COMPLETED ? firstId : secondId;
		await().atMost(Duration.ofSeconds(10))
				.untilAsserted(() -> assertThat(storedFile(successfulJobId)).doesNotExist());
		assertThat(storedFile(duplicateJobId)).exists();
	}

	@Test
	void rollsBackCustomersErrorsAndCountersOfFailedChunkAndRetainsSource() {
		AtomicInteger updates = new AtomicInteger();
		doAnswer(invocation -> {
			invocation.callRealMethod();
			if (updates.incrementAndGet() == 2) {
				throw new IllegalStateException("Simulated failure after updating chunk counters");
			}
			return null;
		}).when(jobRepository).updateCounters(anyLong(), anyLong(), anyLong(), anyLong());

		UUID jobId = upload(csvRow("ROLLBACK-1", "40000000082") + "ROLLBACK-2,Ada\n"
				+ csvRow("ROLLBACK-3", "50000000050") + "ROLLBACK-4,Ada\n");

		ImportJobResponse job = awaitFinished(jobId);

		assertThat(updates.get()).isEqualTo(2);
		assertThat(job.status()).isEqualTo(ImportJobStatus.FAILED);
		assertThat(job.failureReason()).isEqualTo("Batch processing failed.");
		assertThat(job.totalRecords()).isEqualTo(4L);
		assertThat(job.processedRecords()).isEqualTo(2);
		assertThat(job.successRecords()).isEqualTo(1);
		assertThat(job.errorRecords()).isEqualTo(1);
		assertThat(job.duplicateRecords()).isZero();
		assertThat(query.getCustomers(jobId, 0, 10).content()).singleElement()
				.satisfies(customer -> assertThat(customer.customerId()).isEqualTo("ROLLBACK-1"));
		assertThat(query.getErrors(jobId, 0, 10).content()).extracting(ImportErrorResponse::customerId)
				.containsExactly("ROLLBACK-2");
		assertThat(storedFile(jobId)).exists();
	}

	@Test
	void marksJobFailedWhenCsvCannotBeReadBeforeBatchStarts() {
		UUID jobId = uploadCsv(HEADER + "\"unterminated\n");

		ImportJobResponse job = awaitFinished(jobId);

		assertThat(job.status()).isEqualTo(ImportJobStatus.FAILED);
		assertThat(job.startedAt()).isNotNull();
		assertThat(job.failureReason()).isEqualTo("Import could not be started or processed.");
		assertThat(job.processedRecords()).isZero();
		assertThat(storedFile(jobId)).exists();
	}

	@Test
	void rejectsIncorrectCsvHeaderBeforeStoringFileOrCreatingJob() {
		long jobsBefore = query.getJobs(0, 1).totalElements();

		assertThatThrownBy(() -> uploadCsv("23413;423dsd\n"))
				.isInstanceOf(InvalidFileException.class)
				.hasMessageContaining("CSV başlıkları geçersiz")
				.hasMessageContaining("Customer ID, First Name, Last Name");

		verify(storage, never()).store(any(), any());
		assertThat(query.getJobs(0, 1).totalElements()).isEqualTo(jobsBefore);
	}

	private UUID upload(String rows) {
		return uploadCsv(HEADER + rows);
	}

	private UUID uploadCsv(String csv) {
		byte[] contents = csv.getBytes(StandardCharsets.UTF_8);
		return uploader.upload(new MockMultipartFile("file", "customers.csv", "text/csv", contents)).jobId();
	}

	private Path storedFile(UUID jobId) {
		return uploadDirectory.resolve(jobId + ".csv");
	}

	private ImportJobResponse awaitFinished(UUID jobId) {
		return await().atMost(Duration.ofSeconds(20)).until(() -> query.getJob(jobId),
				job -> job.completedAt() != null);
	}

	private String csvRow(String customerId, String nationalId) {
		return "%s,Ada,Kaya,%s,ada@example.test,+905321234567,1990-05-10,2025-02-03T04:05:06Z\n"
				.formatted(customerId, nationalId);
	}
}
