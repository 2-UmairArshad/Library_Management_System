package com.uet.lms.util;

import com.uet.lms.dto.ApiResponse;
import com.uet.lms.dto.PageResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

public final class ResponseBuilder {
    private ResponseBuilder() {}

    public static <T> ResponseEntity<ApiResponse<T>> ok(String message, T data) {
        return ResponseEntity.ok(ApiResponse.ok(message, data));
    }

    public static <T> ResponseEntity<ApiResponse<T>> created(String message, T data) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(message, data));
    }

    public static <T> PageResponse<T> page(List<T> all, int page, int size) {
        int from = Math.min(page * size, all.size());
        int to = Math.min(from + size, all.size());
        int totalPages = size == 0 ? 0 : (int) Math.ceil(all.size() / (double) size);
        return PageResponse.<T>builder()
                .items(all.subList(from, to))
                .page(page)
                .size(size)
                .total(all.size())
                .totalPages(totalPages)
                .build();
    }
}
