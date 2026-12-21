package com.uet.lms.controller;

import com.uet.lms.dto.ApiResponse;
import com.uet.lms.dto.CirculationDtos;
import com.uet.lms.dto.PageResponse;
import com.uet.lms.security.SecurityUtils;
import com.uet.lms.service.BorrowService;
import com.uet.lms.util.ResponseBuilder;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/borrow")
@RequiredArgsConstructor
public class BorrowController {
    private final BorrowService borrowService;

    @GetMapping
    @PreAuthorize("hasAnyRole('USER','LIBRARIAN','LIBRARIAN_ASSISTANT')")
    public ResponseEntity<ApiResponse<PageResponse<CirculationDtos.BorrowResponse>>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String tab,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ResponseBuilder.ok("Borrows", borrowService.list(SecurityUtils.currentUser(), search, tab, page, size));
    }

    @GetMapping("/dashboard")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<ApiResponse<CirculationDtos.UserDashboard>> dashboard() {
        return ResponseBuilder.ok("Dashboard", borrowService.dashboard(SecurityUtils.currentUser()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('USER','LIBRARIAN','LIBRARIAN_ASSISTANT')")
    public ResponseEntity<ApiResponse<CirculationDtos.BorrowResponse>> get(@PathVariable String id) {
        return ResponseBuilder.ok("Borrow", borrowService.get(id, SecurityUtils.currentUser()));
    }

    @PostMapping("/issue")
    @PreAuthorize("hasAnyRole('LIBRARIAN','LIBRARIAN_ASSISTANT')")
    public ResponseEntity<ApiResponse<CirculationDtos.BorrowResponse>> issue(@Valid @RequestBody CirculationDtos.IssueRequest request) {
        return ResponseBuilder.created("Book issued", borrowService.issue(request, SecurityUtils.currentUser()));
    }

    @PostMapping("/return")
    @PreAuthorize("hasAnyRole('LIBRARIAN','LIBRARIAN_ASSISTANT')")
    public ResponseEntity<ApiResponse<CirculationDtos.BorrowResponse>> returnBook(@Valid @RequestBody CirculationDtos.ReturnRequest request) {
        return ResponseBuilder.ok("Return processed", borrowService.returnBook(request, SecurityUtils.currentUser()));
    }
}
