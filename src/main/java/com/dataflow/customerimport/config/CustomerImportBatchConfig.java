package com.dataflow.customerimport.config;

import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

import com.dataflow.customerimport.batch.listener.CustomerImportJobListener;
import com.dataflow.customerimport.batch.processor.CustomerItemProcessor;
import com.dataflow.customerimport.batch.reader.CustomerItemReader;
import com.dataflow.customerimport.batch.writer.CustomerItemWriter;

import com.dataflow.customerimport.dto.CustomerCsvRow;
import com.dataflow.customerimport.dto.CustomerValidationResult;

import com.dataflow.customerimport.repository.CustomerBatchRepository;
import com.dataflow.customerimport.repository.ImportErrorBatchRepository;
import com.dataflow.customerimport.repository.ImportJobBatchRepository;

import com.dataflow.customerimport.service.FileStorageService;

@Configuration
public class CustomerImportBatchConfig {

	@Bean
	@StepScope
	public CustomerItemReader customerItemReader(

			@Value("#{jobParameters['storagePath']}") String storagePath,

			FileStorageService storageService) {

		return new CustomerItemReader(storageService.resolvePath(storagePath));
	}

	@Bean
	@StepScope
	public CustomerItemWriter customerItemWriter(

			@Value("#{jobParameters['importJobId']}") Long importJobId,

			CustomerBatchRepository customerRepository, ImportErrorBatchRepository errorRepository,
			ImportJobBatchRepository jobRepository) {

		return new CustomerItemWriter(importJobId, customerRepository, errorRepository, jobRepository);
	}

	@Bean
	public Step customerImportStep(JobRepository jobRepository, PlatformTransactionManager transactionManager,
			CustomerItemReader customerItemReader, CustomerItemProcessor customerItemProcessor,
			CustomerItemWriter customerItemWriter, @Value("${app.batch.chunk-size:1000}") int chunkSize) {

		return new StepBuilder("customerImportStep", jobRepository)
				.<CustomerCsvRow, CustomerValidationResult>chunk(chunkSize).transactionManager(transactionManager)
				.reader(customerItemReader).processor(customerItemProcessor).writer(customerItemWriter).build();
	}

	@Bean
	public Job customerImportJob(JobRepository jobRepository, Step customerImportStep,
			CustomerImportJobListener listener) {

		return new JobBuilder("customerImportJob", jobRepository).listener(listener).start(customerImportStep).build();
	}
	
}