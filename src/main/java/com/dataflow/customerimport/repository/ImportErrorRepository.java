package com.dataflow.customerimport.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.dataflow.customerimport.entity.ImportError;

@Repository
public interface ImportErrorRepository
        extends JpaRepository<ImportError, Long> {

    Page<ImportError> findByImportJobId(
            Long importJobId, Pageable pageable);

}