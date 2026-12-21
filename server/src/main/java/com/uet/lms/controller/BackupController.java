package com.uet.lms.controller;

import com.uet.lms.dto.AdminDtos;
import com.uet.lms.dto.ApiResponse;
import com.uet.lms.dto.PageResponse;
import com.uet.lms.security.SecurityUtils;
import com.uet.lms.service.BackupService;
import com.uet.lms.util.ResponseBuilder;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/backups")
@RequiredArgsConstructor
public class BackupController {
    private final BackupService backupService;

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<AdminDtos.BackupResponse>>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ResponseBuilder.ok("Backups", backupService.list(search, status, sort, page, size));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<AdminDtos.BackupResponse>> create() {
        return ResponseBuilder.created("Backup created", backupService.create(SecurityUtils.currentUser()));
    }

    @PostMapping("/{id}/restore")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<AdminDtos.BackupResponse>> restore(@PathVariable String id,
                                                                         @Valid @RequestBody AdminDtos.RestoreRequest request) {
        return ResponseBuilder.ok("Backup restored. Please sign in again.",
                backupService.restore(id, request.getMode(), SecurityUtils.currentUser()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable String id) {
        backupService.delete(id, SecurityUtils.currentUser());
        return ResponseBuilder.ok("Backup deleted", null);
    }
}
