package com.dataflow.customerimport.mapper;

import org.springframework.stereotype.Component;

import com.dataflow.customerimport.dto.ImportErrorResponse;
import com.dataflow.customerimport.entity.ImportError;

@Component
public class ImportErrorMapper {

    public ImportErrorResponse toResponse(ImportError error) {

        return new ImportErrorResponse(
            error.getRowNumber(),
            error.getCustomerId(),
            error.getErrorType(),
            error.getErrorMessage(),
            null,
            error.getCreatedAt()
        );
    }
}