package com.dataflow.customerimport.controller;

import java.util.UUID;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import com.dataflow.customerimport.dto.CustomerResponse;
import com.dataflow.customerimport.dto.ImportErrorResponse;
import com.dataflow.customerimport.dto.ImportJobResponse;
import com.dataflow.customerimport.dto.ImportSummaryResponse;
import com.dataflow.customerimport.dto.ImportUploadResponse;
import com.dataflow.customerimport.dto.PageResponse;
import com.dataflow.customerimport.service.CsvExportService;
import com.dataflow.customerimport.service.ImportJobService;
import com.dataflow.customerimport.service.ImportQueryService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/imports")
@RequiredArgsConstructor
public class ImportController {

	private final ImportJobService importJobService;

	private final ImportQueryService importQueryService;

	private final CsvExportService csvExportService;
	
	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<ImportUploadResponse> upload(@RequestParam("file") MultipartFile file) {

		ImportUploadResponse response = importJobService.upload(file);

		return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
	}

	@GetMapping
	public PageResponse<ImportJobResponse> getJobs(@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {

		return importQueryService.getJobs(page, size);
	}

	@GetMapping("/{jobId}")
	public ImportJobResponse getJob(@PathVariable UUID jobId) {

		return importQueryService.getJob(jobId);
	}

	@GetMapping("/{jobId}/customers")
	public PageResponse<CustomerResponse> getCustomers(@PathVariable UUID jobId,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {

		return importQueryService.getCustomers(jobId, page, size);
	}

	@GetMapping("/{jobId}/errors")
	public PageResponse<ImportErrorResponse> getErrors(@PathVariable UUID jobId,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {

		return importQueryService.getErrors(jobId, page, size);
	}

	@GetMapping("/{jobId}/summary")
	public ImportSummaryResponse getSummary(@PathVariable UUID jobId) {

		return importQueryService.getSummary(jobId);
	}
	
	@GetMapping("/{jobId}/customers/export")
	public ResponseEntity<StreamingResponseBody> exportCustomers(
	        @PathVariable UUID jobId) {

	    importQueryService.getJob(jobId);

	    StreamingResponseBody body = outputStream ->
	        csvExportService.exportCustomers(
	            jobId, outputStream
	        );

	    return ResponseEntity.ok()
	        .header(
	            HttpHeaders.CONTENT_DISPOSITION,
	            "attachment; filename=\"customers-"
	                + jobId + ".csv\""
	        )
	        .contentType(
	            MediaType.parseMediaType(
	                "text/csv;charset=UTF-8"
	            )
	        )
	        .body(body);
	}

	@GetMapping("/{jobId}/errors/export")
	public ResponseEntity<StreamingResponseBody> exportErrors(@PathVariable UUID jobId) {

		importQueryService.getJob(jobId);

		StreamingResponseBody body = outputStream -> csvExportService.exportErrors(jobId, outputStream);

		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"errors-" + jobId + ".csv\"")
				.contentType(MediaType.parseMediaType("text/csv;charset=UTF-8")).body(body);
	}

}