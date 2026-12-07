package com.dataflow.customerimport.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class BatchExecutorConfig {

	@Bean("importTaskExecutor")
	public ThreadPoolTaskExecutor importTaskExecutor(

			@Value("${app.batch.parallel-files:3}") int parallelFiles,

			@Value("${app.batch.queue-capacity:20}") int queueCapacity) {

		ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();

		executor.setCorePoolSize(parallelFiles);
		executor.setMaxPoolSize(parallelFiles);
		executor.setQueueCapacity(queueCapacity);

		executor.setThreadNamePrefix("csv-import-");

		executor.setWaitForTasksToCompleteOnShutdown(true);
		executor.setAwaitTerminationSeconds(60);

		return executor;
	}
}