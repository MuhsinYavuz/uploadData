package com.dataflow.customerimport.exception;

import java.time.Instant;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.dataflow.customerimport.dto.ApiErrorResponse;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(InvalidFileException.class)
	public ResponseEntity<ApiErrorResponse> handleInvalidFile(InvalidFileException ex, HttpServletRequest request) {

		return buildResponse(HttpStatus.BAD_REQUEST, ex.getMessage(), request);
	}

	@ExceptionHandler(ResourceNotFoundException.class)
	public ResponseEntity<ApiErrorResponse> handleNotFound(ResourceNotFoundException ex, HttpServletRequest request) {

		return buildResponse(HttpStatus.NOT_FOUND, ex.getMessage(), request);
	}

	@ExceptionHandler(FileStorageException.class)
	public ResponseEntity<ApiErrorResponse> handleFileStorage(FileStorageException ex, HttpServletRequest request) {

		log.error("File storage operation failed.", ex);

		return buildResponse(HttpStatus.INTERNAL_SERVER_ERROR, "File storage operation failed.", request);
	}

	@ExceptionHandler(MaxUploadSizeExceededException.class)
	public ResponseEntity<ApiErrorResponse> handleMaxUploadSize(MaxUploadSizeExceededException ex,
			HttpServletRequest request) {

		return buildResponse(HttpStatus.PAYLOAD_TOO_LARGE, "The uploaded file exceeds the maximum allowed size.",
				request);
	}

	@ExceptionHandler(MissingServletRequestPartException.class)
	public ResponseEntity<ApiErrorResponse> handleMissingFile(MissingServletRequestPartException ex,
			HttpServletRequest request) {

		return buildResponse(HttpStatus.BAD_REQUEST, "A required request part is missing.", request);
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public ResponseEntity<ApiErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
			HttpServletRequest request) {

		return buildResponse(HttpStatus.BAD_REQUEST, "Invalid request parameter.", request);
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ApiErrorResponse> handleUnexpectedError(Exception ex, HttpServletRequest request) {

		if (ex instanceof org.springframework.web.ErrorResponse error) {
			return buildResponse(org.springframework.http.HttpStatusCode.valueOf(error.getStatusCode().value()),
					"The request could not be processed.", request);
		}

		log.error("An unexpected application error occurred.", ex);

		return buildResponse(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred.", request);
	}

	private ResponseEntity<ApiErrorResponse> buildResponse(org.springframework.http.HttpStatusCode status,
			String message, HttpServletRequest request) {

		HttpStatus resolvedStatus = HttpStatus.resolve(status.value());

		String error = resolvedStatus != null ? resolvedStatus.getReasonPhrase() : "HTTP Error";

		ApiErrorResponse response = new ApiErrorResponse(Instant.now(), status.value(), error, message,
				request.getRequestURI());

		return ResponseEntity.status(status).body(response);
	}
}