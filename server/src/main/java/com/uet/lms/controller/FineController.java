package com.uet.lms.controller;

import com.uet.lms.dto.ApiResponse;
import com.uet.lms.dto.CirculationDtos;
import com.uet.lms.dto.PageResponse;
import com.uet.lms.security.SecurityUtils;
import com.uet.lms.service.FineService;
import com.uet.lms.util.ResponseBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/fines")
@RequiredArgsConstructor
public class FineController {
    private final FineService fineService;

    @GetMapping
    @PreAuthorize("hasAnyRole('USER','LIBRARIAN','LIBRARIAN_ASSISTANT')")
    public ResponseEntity<ApiResponse<PageResponse<CirculationDtos.FineResponse>>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String paid,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ResponseBuilder.ok("Fines",
                fineService.list(SecurityUtils.currentUser(), search, type, paid, page, size));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('USER','LIBRARIAN','LIBRARIAN_ASSISTANT')")
    public ResponseEntity<ApiResponse<CirculationDtos.FineResponse>> get(@PathVariable String id) {
        return ResponseBuilder.ok("Fine", fineService.get(id, SecurityUtils.currentUser()));
    }

    @GetMapping("/by-borrow/{borrowId}")
    @PreAuthorize("hasAnyRole('USER','LIBRARIAN','LIBRARIAN_ASSISTANT')")
    public ResponseEntity<ApiResponse<CirculationDtos.FineSummary>> byBorrow(@PathVariable String borrowId) {
        return ResponseBuilder.ok("Fine summary", fineService.summaryForBorrow(borrowId));
    }

    @PostMapping("/collect/{borrowId}")
    @PreAuthorize("hasAnyRole('LIBRARIAN','LIBRARIAN_ASSISTANT')")
    public ResponseEntity<ApiResponse<CirculationDtos.FineSummary>> collect(@PathVariable String borrowId) {
        return ResponseBuilder.ok("Payment collected", fineService.collect(borrowId, SecurityUtils.currentUser()));
    }
}
