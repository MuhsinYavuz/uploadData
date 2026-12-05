package com.dataflow.customerimport.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.dataflow.customerimport.entity.ImportJob;

@Repository
public interface ImportJobRepository
        extends JpaRepository<ImportJob, Long> {

    Optional<ImportJob> findByJobUuid(UUID jobUuid);

}