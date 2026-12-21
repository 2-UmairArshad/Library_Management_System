package com.uet.lms.controller;

import com.uet.lms.dto.ApiResponse;
import com.uet.lms.dto.OrderDtos;
import com.uet.lms.dto.PageResponse;
import com.uet.lms.security.SecurityUtils;
import com.uet.lms.service.OrderService;
import com.uet.lms.util.ResponseBuilder;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/order")
@RequiredArgsConstructor
public class OrderController {
    private final OrderService orderService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','SUPPLIER')")
    public ResponseEntity<ApiResponse<PageResponse<OrderDtos.OrderResponse>>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ResponseBuilder.ok("Orders",
                orderService.list(SecurityUtils.currentUser(), search, status, page, size));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<OrderDtos.OrderResponse>> create(@Valid @RequestBody OrderDtos.CreateOrderRequest request) {
        return ResponseBuilder.created("Order created", orderService.create(request, SecurityUtils.currentUser()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPPLIER')")
    public ResponseEntity<ApiResponse<OrderDtos.OrderResponse>> get(@PathVariable String id) {
        return ResponseBuilder.ok("Order", orderService.get(id, SecurityUtils.currentUser()));
    }

    @PutMapping("/{id}/save")
    @PreAuthorize("hasRole('SUPPLIER')")
    public ResponseEntity<ApiResponse<OrderDtos.OrderResponse>> save(@PathVariable String id,
                                                                     @Valid @RequestBody OrderDtos.ProcessOrderRequest request) {
        return ResponseBuilder.ok("Order saved", orderService.saveDraft(id, request, SecurityUtils.currentUser()));
    }

    @PutMapping("/{id}/process")
    @PreAuthorize("hasRole('SUPPLIER')")
    public ResponseEntity<ApiResponse<OrderDtos.OrderResponse>> process(@PathVariable String id,
                                                                        @Valid @RequestBody OrderDtos.ProcessOrderRequest request) {
        return ResponseBuilder.ok("Order processed", orderService.process(id, request, SecurityUtils.currentUser()));
    }

    @PutMapping("/{id}/deliver")
    @PreAuthorize("hasRole('SUPPLIER')")
    public ResponseEntity<ApiResponse<OrderDtos.OrderResponse>> deliver(@PathVariable String id) {
        return ResponseBuilder.ok("Order delivered", orderService.deliver(id, SecurityUtils.currentUser()));
    }

    @PutMapping("/{id}/confirm")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<OrderDtos.OrderResponse>> confirm(@PathVariable String id) {
        return ResponseBuilder.ok("Order confirmed", orderService.confirm(id, SecurityUtils.currentUser()));
    }
}
