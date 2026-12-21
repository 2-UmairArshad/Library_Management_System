package com.uet.lms.dto;

import com.uet.lms.model.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

public class AuthDtos {
    @Data
    public static class RegisterRequest {
        @NotBlank
        private String name;
        @NotBlank
        @Email
        private String email;
        @NotBlank
        @Size(min = 8, max = 16)
        private String password;
    }

    @Data
    public static class VerifyOtpRequest {
        @NotBlank
        @Email
        private String email;
        @NotBlank
        private String otp;
    }

    @Data
    public static class EmailRequest {
        @NotBlank
        @Email
        private String email;
    }

    @Data
    public static class LoginRequest {
        @NotBlank
        @Email
        private String email;
        @NotBlank
        private String password;
    }

    @Data
    public static class ResetPasswordRequest {
        @NotBlank
        private String token;
        @NotBlank
        @Size(min = 8, max = 16)
        private String password;
        @NotBlank
        private String confirmPassword;
    }

    @Data
    public static class UpdatePasswordRequest {
        @NotBlank
        private String currentPassword;
        @NotBlank
        @Size(min = 8, max = 16)
        private String newPassword;
        @NotBlank
        private String confirmPassword;
    }

    @Data
    public static class UpdateCredentialsRequest {
        @NotBlank
        private String name;
        @NotBlank
        @Email
        private String email;
        private String currentPassword;
        @Size(min = 8, max = 16)
        private String newPassword;
        private String confirmPassword;
    }

    @Data
    public static class MeResponse {
        private String id;
        private String name;
        private String email;
        private Role role;
        private boolean verified;
        private boolean active;
    }
}
