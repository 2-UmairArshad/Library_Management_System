package com.uet.lms.controller;

import com.uet.lms.dto.ApiResponse;
import com.uet.lms.dto.PageResponse;
import com.uet.lms.model.ActivityLog;
import com.uet.lms.security.SecurityUtils;
import com.uet.lms.service.ActivityLogService;
import com.uet.lms.util.ResponseBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/activity-logs")
@RequiredArgsConstructor
public class ActivityLogController {
    private final ActivityLogService activityLogService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','LIBRARIAN','LIBRARIAN_ASSISTANT')")
    public ResponseEntity<ApiResponse<PageResponse<ActivityLog>>> list(
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ResponseBuilder.ok("Activity logs", activityLogService.list(
                SecurityUtils.currentUser(), module, action, status, from, to, q, limit, page, size));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','LIBRARIAN','LIBRARIAN_ASSISTANT')")
    public ResponseEntity<ApiResponse<ActivityLog>> get(@PathVariable String id) {
        return ResponseBuilder.ok("Activity log", activityLogService.get(id, SecurityUtils.currentUser()));
    }
}
