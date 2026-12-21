package com.uet.lms.dto;

import com.uet.lms.model.OrderItem;
import com.uet.lms.model.OrderStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public class OrderDtos {
    @Data
    public static class CreateItem {
        @NotBlank
        private String title;
        @NotBlank
        private String author;
        @NotNull
        @Min(1)
        private Integer requestedQty;
    }

    @Data
    public static class CreateOrderRequest {
        @NotBlank
        private String supplierId;
        @NotEmpty
        @Valid
        private List<CreateItem> items;
    }

    @Data
    public static class ProcessItem {
        @NotBlank
        private String title;
        @NotBlank
        private String author;
        @NotNull
        private Integer availableQty;
        @NotNull
        private BigDecimal pricePerUnit;
    }

    @Data
    public static class ProcessOrderRequest {
        @NotEmpty
        @Valid
        private List<ProcessItem> items;
    }

    @Data
    @Builder
    public static class OrderResponse {
        private String id;
        private String orderId;
        private String supplierId;
        private String supplierName;
        private List<OrderItem> items;
        private OrderStatus status;
        private BigDecimal payableTotal;
        private String createdBy;
        private Instant createdAt;
        private Instant updatedAt;
    }
}
