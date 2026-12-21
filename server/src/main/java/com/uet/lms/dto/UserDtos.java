package com.uet.lms.dto;

import com.uet.lms.model.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

public class UserDtos {
    @Data
    public static class CreateUserRequest {
        @NotBlank
        private String name;
        @NotBlank
        @Email
        private String email;
        @NotBlank
        @Size(min = 8, max = 16)
        private String password;
        @NotNull
        private Role role;
    }

    @Data
    public static class RoleRequest {
        @NotNull
        private Role role;
    }

    @Data
    public static class StatusRequest {
        @NotNull
        private Boolean active;
    }

    @Data
    @Builder
    public static class UserResponse {
        private String id;
        private String name;
        private String email;
        private Role role;
        private boolean verified;
        private boolean active;
        private Instant createdAt;
    }
}
