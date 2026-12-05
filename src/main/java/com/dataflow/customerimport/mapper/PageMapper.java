package com.dataflow.customerimport.mapper;

import java.util.function.Function;

import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

import com.dataflow.customerimport.dto.PageResponse;

@Component
public class PageMapper {

    public <T, R> PageResponse<R> toResponse(
            Page<T> page, Function<T, R> mapper) {

        return new PageResponse<>(
            page.getContent()
                .stream()
                .map(mapper)
                .toList(),
            page.getNumber(),
            page.getSize(),
            page.getTotalElements(),
            page.getTotalPages(),
            page.isFirst(),
            page.isLast()
        );
    }
}