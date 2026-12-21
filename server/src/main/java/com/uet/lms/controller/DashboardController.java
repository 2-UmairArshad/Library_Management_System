package com.uet.lms.controller;

import com.uet.lms.dto.AdminDtos;
import com.uet.lms.dto.ApiResponse;
import com.uet.lms.service.DashboardService;
import com.uet.lms.util.ResponseBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
public class DashboardController {
    private final DashboardService dashboardService;

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<AdminDtos.AdminDashboard>> admin() {
        return ResponseBuilder.ok("Admin dashboard", dashboardService.admin());
    }
}
