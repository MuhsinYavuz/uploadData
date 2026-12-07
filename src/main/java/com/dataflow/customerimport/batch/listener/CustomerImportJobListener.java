package com.dataflow.customerimport.batch.listener;

import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.listener.JobExecutionListener;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class CustomerImportJobListener implements JobExecutionListener {


	@Override
	public void beforeJob(JobExecution jobExecution) {

		long importJobId = jobExecution.getJobParameters().getLong("importJobId");
		log.info("Customer import job started. ImportJobId={}", importJobId);
	}

	@Override
	public void afterJob(JobExecution jobExecution) {

		long importJobId = jobExecution.getJobParameters().getLong("importJobId");
		log.info("Customer import job finished. ImportJobId={}, status={}", importJobId, jobExecution.getStatus());
	}
}