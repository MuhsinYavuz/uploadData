package com.dataflow.customerimport.service;

import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;

import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import com.dataflow.customerimport.repository.ImportJobBatchRepository;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class ImportJobLauncherService {

	private final JobOperator jobOperator;
	private final Job customerImportJob;
	private final ThreadPoolTaskExecutor taskExecutor;
	private final ImportJobBatchRepository jobRepository;
	private final FileStorageService storageService;
	private final CsvReaderService csvReaderService;

	public ImportJobLauncherService(JobOperator jobOperator, Job customerImportJob,
			@Qualifier("importTaskExecutor") ThreadPoolTaskExecutor taskExecutor,
			ImportJobBatchRepository jobRepository, FileStorageService storageService,
			CsvReaderService csvReaderService) {
		this.jobOperator = jobOperator;
		this.customerImportJob = customerImportJob;
		this.taskExecutor = taskExecutor;
		this.jobRepository = jobRepository;
		this.storageService = storageService;
		this.csvReaderService = csvReaderService;
	}

	public void launch(long importJobId, String storagePath) {
		try {
			taskExecutor.execute(() -> processJob(importJobId, storagePath));
		} catch (RuntimeException ex) {
			log.error("Import job could not be queued. ImportJobId={}, errorType={}",
					importJobId, ex.getClass().getSimpleName());
			jobRepository.markFailedIfPending(importJobId, "Import execution queue is unavailable.");
		}
	}

	private void processJob(long importJobId, String storagePath) {
		Optional<UUID> uploadedFileToDelete;
		try {
			if (!jobRepository.markProcessing(importJobId)) {
				return;
			}
			Path filePath = storageService.resolvePath(storagePath);
			long totalRecords = csvReaderService.countRecords(filePath);
			jobRepository.updateTotalRecords(importJobId, totalRecords);
			JobParameters parameters = new JobParametersBuilder().addLong("importJobId", importJobId)
					.addString("storagePath", storagePath).toJobParameters();

			// The outer executor makes uploads asynchronous. Spring Batch runs the job synchronously here.
			JobExecution execution = jobOperator.start(customerImportJob, parameters);
			boolean completed = execution.getStatus() == BatchStatus.COMPLETED;
			uploadedFileToDelete = jobRepository.markFinished(importJobId, completed, "Batch processing failed.");
		} catch (Exception ex) {
			log.error("Import execution failed. ImportJobId={}, errorType={}",
					importJobId, ex.getClass().getSimpleName());
			String reason = "Import could not be started or processed.";
			try {
				jobRepository.markFinished(importJobId, false, reason);
				jobRepository.markFailedIfPending(importJobId, reason);
			} catch (RuntimeException statusError) {
				log.error("Failed to persist import failure. ImportJobId={}, errorType={}",
						importJobId, statusError.getClass().getSimpleName());
			}
			return;
		}
		uploadedFileToDelete.ifPresent(storageService::delete);
	}
}
