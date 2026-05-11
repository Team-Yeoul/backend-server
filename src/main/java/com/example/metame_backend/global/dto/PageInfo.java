package com.example.metame_backend.global.dto;

import org.springframework.data.domain.Page;

public record PageInfo(
        int currentPage,
        int totalPages,
        long totalElements,
        int size
) {
    public static PageInfo from(Page<?> page) {
        return new PageInfo(
                page.getNumber() + 1,  // 0-indexed → 1-indexed
                page.getTotalPages(),
                page.getTotalElements(),
                page.getSize()
        );
    }
}
