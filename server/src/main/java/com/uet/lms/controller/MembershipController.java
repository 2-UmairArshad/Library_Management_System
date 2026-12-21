package com.uet.lms.controller;

import com.uet.lms.dto.ApiResponse;
import com.uet.lms.dto.PageResponse;
import com.uet.lms.dto.UserDtos;
import com.uet.lms.service.UserService;
import com.uet.lms.util.ResponseBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/memberships")
@RequiredArgsConstructor
public class MembershipController {
    private final UserService userService;

    @GetMapping
    @PreAuthorize("hasAnyRole('LIBRARIAN','LIBRARIAN_ASSISTANT','ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<UserDtos.UserResponse>>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ResponseBuilder.ok("Members", userService.list(search, "USER", status, page, size));
    }
}
