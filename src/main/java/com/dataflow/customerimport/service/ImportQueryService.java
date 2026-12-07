package com.dataflow.customerimport.service;

import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.dataflow.customerimport.dto.*;
import com.dataflow.customerimport.entity.ImportJob;
import com.dataflow.customerimport.exception.ResourceNotFoundException;
import com.dataflow.customerimport.mapper.*;
import com.dataflow.customerimport.repository.*;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ImportQueryService {

	private final ImportJobRepository importJobRepository;
	private final CustomerRepository customerRepository;
	private final ImportErrorRepository importErrorRepository;

	private final ImportJobMapper importJobMapper;
	private final CustomerMapper customerMapper;
	private final ImportErrorMapper importErrorMapper;
	private final PageMapper pageMapper;

	public PageResponse<ImportJobResponse> getJobs(int page, int size) {

		Pageable pageable = createPageable(page, size, Sort.by("uploadedAt", "id").descending());

		return pageMapper.toResponse(importJobRepository.findAll(pageable), importJobMapper::toResponse);
	}

	public ImportJobResponse getJob(UUID jobId) {

		return importJobMapper.toResponse(findJob(jobId));
	}

	public PageResponse<CustomerResponse> getCustomers(UUID jobId, int page, int size) {

		ImportJob job = findJob(jobId);

		Pageable pageable = createPageable(page, size, Sort.by("id").ascending());

		return pageMapper.toResponse(customerRepository.findByImportJobId(job.getId(), pageable),
				customerMapper::toResponse);
	}

	public PageResponse<CustomerResponse> getCustomers(int page, int size) {
		Pageable pageable = createPageable(page, size, Sort.by("id").descending());
		return pageMapper.toResponse(customerRepository.findAll(pageable), customerMapper::toResponse);
	}

	public PageResponse<ImportErrorResponse> getErrors(UUID jobId, int page, int size) {

		ImportJob job = findJob(jobId);

		Pageable pageable = createPageable(page, size, Sort.by("rowNumber").ascending());

		return pageMapper.toResponse(importErrorRepository.findByImportJobId(job.getId(), pageable),
				importErrorMapper::toResponse);
	}

	private ImportJob findJob(UUID jobId) {

		return importJobRepository.findByJobUuid(jobId)
				.orElseThrow(() -> new ResourceNotFoundException("Import job not found: " + jobId));
	}

	private Pageable createPageable(int page, int size, Sort sort) {

		int safePage = Math.max(0, page);
		int safeSize = Math.max(1, Math.min(size, 200));

		return PageRequest.of(safePage, safeSize, sort);
	}
	
	public ImportSummaryResponse getSummary(UUID jobId) {

		ImportJob job = findJob(jobId);

		ImportJobResponse response = importJobMapper.toResponse(job);

		Double successRate = job.getProcessedRecords() > 0
				? Math.round((job.getSuccessRecords() * 10000.0) / job.getProcessedRecords()) / 100.0
				: null;

		Long durationMillis = null;

		if (job.getStartedAt() != null) {

			java.time.Instant endTime = job.getCompletedAt() != null ? job.getCompletedAt() : java.time.Instant.now();

			durationMillis = java.time.Duration.between(job.getStartedAt(), endTime).toMillis();
		}

		return new ImportSummaryResponse(job.getJobUuid(), job.getStatus(), job.getTotalRecords(),
				job.getProcessedRecords(), job.getSuccessRecords(), job.getErrorRecords(), job.getDuplicateRecords(),
				response.progressPercentage(), successRate, durationMillis);
	}
}
