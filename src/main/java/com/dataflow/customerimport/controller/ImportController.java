package com.dataflow.customerimport.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.dataflow.customerimport.dto.ImportUploadResponse;
import com.dataflow.customerimport.service.ImportJobService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/imports")
@RequiredArgsConstructor
public class ImportController {

	private final ImportJobService importJobService;

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<ImportUploadResponse> upload(@RequestParam("file") MultipartFile file) {

		ImportUploadResponse response = importJobService.upload(file);

		return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
	}
}