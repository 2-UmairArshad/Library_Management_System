package com.uet.lms.controller;

import com.uet.lms.dto.ApiResponse;
import com.uet.lms.dto.PageResponse;
import com.uet.lms.dto.UserDtos;
import com.uet.lms.security.SecurityUtils;
import com.uet.lms.service.UserService;
import com.uet.lms.util.ResponseBuilder;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/user")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','LIBRARIAN')")
    public ResponseEntity<ApiResponse<PageResponse<UserDtos.UserResponse>>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ResponseBuilder.ok("Users", userService.list(search, role, status, page, size));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<UserDtos.UserResponse>> create(@Valid @RequestBody UserDtos.CreateUserRequest request) {
        return ResponseBuilder.created("Account created", userService.create(request, SecurityUtils.currentUser()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','LIBRARIAN')")
    public ResponseEntity<ApiResponse<UserDtos.UserResponse>> get(@PathVariable String id) {
        return ResponseBuilder.ok("User", userService.get(id));
    }

    @PutMapping("/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<UserDtos.UserResponse>> role(@PathVariable String id,
                                                                   @Valid @RequestBody UserDtos.RoleRequest request) {
        return ResponseBuilder.ok("Role updated", userService.changeRole(id, request.getRole(), SecurityUtils.currentUser()));
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<UserDtos.UserResponse>> status(@PathVariable String id,
                                                                     @Valid @RequestBody UserDtos.StatusRequest request) {
        return ResponseBuilder.ok("Status updated",
                userService.setActive(id, Boolean.TRUE.equals(request.getActive()), SecurityUtils.currentUser()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable String id) {
        userService.delete(id, SecurityUtils.currentUser());
        return ResponseBuilder.ok("User deleted", null);
    }
}
