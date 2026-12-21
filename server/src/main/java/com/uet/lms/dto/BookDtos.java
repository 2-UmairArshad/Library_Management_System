package com.uet.lms.dto;

import com.uet.lms.model.CopyStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public class BookDtos {
    @Data
    public static class CreateBookRequest {
        @NotBlank
        private String title;
        @NotBlank
        private String author;
        private String isbn;
        @NotNull
        private BigDecimal price;
        @NotNull
        @Min(1)
        private Integer copyCount;
        private Integer conditionLevel;
        private String section;
        private String shelfNo;
    }

    @Data
    public static class UpdateBookRequest {
        @NotBlank
        private String title;
        @NotBlank
        private String author;
        @NotNull
        private BigDecimal price;
    }

    @Data
    public static class AddCopiesRequest {
        @NotNull
        @Min(1)
        private Integer count;
        private Integer conditionLevel;
        private String section;
        private String shelfNo;
    }

    @Data
    public static class UpdateCopyRequest {
        private Integer conditionLevel;
        private CopyStatus status;
        private String section;
        private String shelfNo;
    }

    @Data
    @Builder
    public static class CopyResponse {
        private String id;
        private String bookId;
        private String copyCode;
        private CopyStatus status;
        private int conditionLevel;
        private String section;
        private String shelfNo;
        private String reservedForUserId;
    }

    @Data
    @Builder
    public static class BookResponse {
        private String id;
        private String title;
        private String author;
        private String isbn;
        private BigDecimal price;
        private Instant createdAt;
        private long totalCopies;
        private long availableCopies;
        private List<CopyResponse> copies;
    }
}
