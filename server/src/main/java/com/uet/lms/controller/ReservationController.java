package com.uet.lms.controller;

import com.uet.lms.dto.ApiResponse;
import com.uet.lms.dto.CirculationDtos;
import com.uet.lms.dto.PageResponse;
import com.uet.lms.security.SecurityUtils;
import com.uet.lms.service.ReservationService;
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
@RequestMapping("/api/v1/reservations")
@RequiredArgsConstructor
public class ReservationController {
    private final ReservationService reservationService;

    @GetMapping
    @PreAuthorize("hasAnyRole('USER','LIBRARIAN','LIBRARIAN_ASSISTANT')")
    public ResponseEntity<ApiResponse<PageResponse<CirculationDtos.ReservationResponse>>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ResponseBuilder.ok("Reservations",
                reservationService.list(SecurityUtils.currentUser(), search, status, page, size));
    }

    @PostMapping
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<ApiResponse<CirculationDtos.ReservationResponse>> create(
            @Valid @RequestBody CirculationDtos.ReserveRequest request) {
        return ResponseBuilder.created("Reservation created",
                reservationService.create(request.getBookId(), SecurityUtils.currentUser()));
    }

    @PutMapping("/{id}/cancel")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<ApiResponse<CirculationDtos.ReservationResponse>> cancel(@PathVariable String id) {
        return ResponseBuilder.ok("Reservation cancelled",
                reservationService.cancelOwn(id, SecurityUtils.currentUser()));
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('LIBRARIAN','LIBRARIAN_ASSISTANT')")
    public ResponseEntity<ApiResponse<CirculationDtos.ReservationResponse>> status(
            @PathVariable String id, @Valid @RequestBody CirculationDtos.ReservationStatusRequest request) {
        return ResponseBuilder.ok("Reservation updated",
                reservationService.updateStatus(id, request.getStatus(), SecurityUtils.currentUser()));
    }
}
