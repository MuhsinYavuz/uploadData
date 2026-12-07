package com.dataflow.customerimport.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.dataflow.customerimport.dto.ImportUploadResponse;
import com.dataflow.customerimport.entity.ImportJob;
import com.dataflow.customerimport.mapper.ImportJobMapper;
import com.dataflow.customerimport.repository.ImportJobRepository;
import com.dataflow.customerimport.validation.FileValidator;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ImportJobService {

	private final FileValidator fileValidator;

	private final FileStorageService fileStorageService;

	private final ImportJobRepository importJobRepository;

	private final ImportJobMapper importJobMapper;
	
	private final ImportJobLauncherService jobLauncherService;

	public ImportUploadResponse upload(MultipartFile file) {

		String fileName = fileValidator.validate(file);

		UUID jobUuid = UUID.randomUUID();

		String storagePath = fileStorageService.store(file, jobUuid);

		ImportJob savedJob;

		try {

			ImportJob importJob = new ImportJob(jobUuid, fileName, storagePath, file.getSize());

			savedJob = importJobRepository.saveAndFlush(importJob);

		} catch (RuntimeException e) {

			log.error("Import job registration failed. Source file retained. Job UUID: {}", jobUuid);

			throw e;
		}

		log.info("Import job created. Job UUID: {}", jobUuid);
		
		jobLauncherService.launch(savedJob.getId(), savedJob.getStoragePath());

		return importJobMapper.toUploadResponse(savedJob);
	}
}
