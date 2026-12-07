package com.dataflow.customerimport.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MultipartFile;

import com.dataflow.customerimport.dto.CustomerResponse;
import com.dataflow.customerimport.dto.ImportErrorResponse;
import com.dataflow.customerimport.dto.ImportJobResponse;
import com.dataflow.customerimport.dto.ImportSummaryResponse;
import com.dataflow.customerimport.dto.ImportUploadResponse;
import com.dataflow.customerimport.dto.PageResponse;
import com.dataflow.customerimport.enums.ImportErrorType;
import com.dataflow.customerimport.enums.ImportJobStatus;
import com.dataflow.customerimport.exception.ResourceNotFoundException;
import com.dataflow.customerimport.service.CsvExportService;
import com.dataflow.customerimport.service.ImportJobService;
import com.dataflow.customerimport.service.ImportQueryService;

@WebMvcTest(ImportController.class)
class ImportControllerTest {

	private static final UUID JOB_ID = UUID.fromString("614ae0f7-4028-4d71-b54b-7ce51a261021");
	private static final Instant TIMESTAMP = Instant.parse("2025-02-03T04:05:06Z");
	private static final String IMPORTS = "/api/imports";

	@Autowired
	MockMvc mvc;

	@MockitoBean
	ImportJobService uploader;

	@MockitoBean
	ImportQueryService query;

	@MockitoBean
	CsvExportService exports;

	@Test
	void acceptsMultipartUploadAndReturnsJobId() throws Exception {
		byte[] bytes = "Customer ID\nSYN-1\n".getBytes(StandardCharsets.UTF_8);
		MockMultipartFile csv = new MockMultipartFile("file", "sample.csv", "text/csv", bytes);
		when(uploader.upload(any(MultipartFile.class))).thenReturn(
				new ImportUploadResponse(JOB_ID, "sample.csv", bytes.length, ImportJobStatus.PENDING, TIMESTAMP));

		mvc.perform(multipart(IMPORTS).file(csv))
				.andExpect(status().isAccepted())
				.andExpect(jsonPath("$.jobId").value(JOB_ID.toString()))
				.andExpect(jsonPath("$.fileName").value("sample.csv"))
				.andExpect(jsonPath("$.status").value("PENDING"));
	}

	@Test
	void reportsMissingMultipartPart() throws Exception {
		mvc.perform(multipart(IMPORTS))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("A required request part is missing."));
	}

	@Test
	void returnsJobHistoryAndDetails() throws Exception {
		ImportJobResponse job = completedJob();
		when(query.getJobs(0, 20)).thenReturn(firstPage(job));
		when(query.getJob(JOB_ID)).thenReturn(job);

		mvc.perform(get(IMPORTS))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].jobId").value(JOB_ID.toString()))
				.andExpect(jsonPath("$.totalElements").value(1));
		mvc.perform(get(IMPORTS + "/{jobId}", JOB_ID))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("PARTIALLY_COMPLETED"))
				.andExpect(jsonPath("$.processedRecords").value(2))
				.andExpect(jsonPath("$.completedAt").exists());
	}

	@Test
	void returnsCustomersErrorsAndSummary() throws Exception {
		CustomerResponse customer = new CustomerResponse("SYN-1", "Fixture", "Record", "10000000078",
				"fixture@example.test", "+12025550100", LocalDate.of(1990, 1, 1), TIMESTAMP, TIMESTAMP);
		ImportErrorResponse error = new ImportErrorResponse(3, "SYN-2", ImportErrorType.INVALID_FORMAT,
				"Invalid column count", null, TIMESTAMP);
		when(query.getCustomers(JOB_ID, 0, 20)).thenReturn(firstPage(customer));
		when(query.getErrors(JOB_ID, 0, 20)).thenReturn(firstPage(error));
		when(query.getSummary(JOB_ID)).thenReturn(new ImportSummaryResponse(JOB_ID,
				ImportJobStatus.PARTIALLY_COMPLETED, 2L, 2, 1, 1, 0, 100.0, 50.0, 100L));

		mvc.perform(get(IMPORTS + "/{jobId}/customers", JOB_ID))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].customerId").value("SYN-1"));
		mvc.perform(get(IMPORTS + "/{jobId}/errors", JOB_ID))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].rowNumber").value(3))
				.andExpect(jsonPath("$.content[0].errorType").value("INVALID_FORMAT"));
		mvc.perform(get(IMPORTS + "/{jobId}/summary", JOB_ID))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.successRate").value(50.0))
				.andExpect(jsonPath("$.errorRecords").value(1));
	}

	@Test
	void returnsClientErrorsForInvalidAndUnknownIds() throws Exception {
		when(query.getJob(JOB_ID)).thenThrow(new ResourceNotFoundException("Import job not found: " + JOB_ID));

		mvc.perform(get(IMPORTS + "/{jobId}", "invalid-id"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("Invalid request parameter."));
		mvc.perform(get(IMPORTS + "/{jobId}", JOB_ID))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404));
		mvc.perform(get(IMPORTS + "/{jobId}/errors/export", JOB_ID))
				.andExpect(status().isNotFound());
	}

	@ParameterizedTest
	@ValueSource(strings = {"customers", "errors"})
	void streamsCsvAttachment(String resource) throws Exception {
		byte[] csv = "\uFEFFFirst,Second\r\nOne,Two\r\n".getBytes(StandardCharsets.UTF_8);
		when(query.getJob(JOB_ID)).thenReturn(completedJob());
		if ("customers".equals(resource)) {
			doAnswer(invocation -> {
				invocation.<OutputStream>getArgument(1).write(csv);
				return null;
			}).when(exports).exportCustomers(eq(JOB_ID), any(OutputStream.class));
		} else {
			doAnswer(invocation -> {
				invocation.<OutputStream>getArgument(1).write(csv);
				return null;
			}).when(exports).exportErrors(eq(JOB_ID), any(OutputStream.class));
		}

		var result = mvc.perform(get(IMPORTS + "/{jobId}/{resource}/export", JOB_ID, resource))
				.andExpect(request().asyncStarted()).andReturn();

		mvc.perform(asyncDispatch(result))
				.andExpect(status().isOk())
				.andExpect(content().contentType(new MediaType("text", "csv", StandardCharsets.UTF_8)))
				.andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
						"attachment; filename=\"" + resource + "-" + JOB_ID + ".csv\""))
				.andExpect(content().bytes(csv));
	}

	private ImportJobResponse completedJob() {
		return new ImportJobResponse(JOB_ID, "sample.csv", 123, ImportJobStatus.PARTIALLY_COMPLETED,
				2L, 2, 1, 1, 0, 100.0, TIMESTAMP, TIMESTAMP, TIMESTAMP, null);
	}

	private <T> PageResponse<T> firstPage(T item) {
		return new PageResponse<>(List.of(item), 0, 20, 1, 1, true, true);
	}
}
