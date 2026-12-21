package com.uet.lms.controller;

import com.uet.lms.dto.ApiResponse;
import com.uet.lms.dto.AuthDtos;
import com.uet.lms.service.AuthService;
import com.uet.lms.util.ResponseBuilder;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<Void>> register(@Valid @RequestBody AuthDtos.RegisterRequest request) {
        authService.register(request);
        return ResponseBuilder.created("Registration successful. Check your email for the OTP.", null);
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<ApiResponse<AuthDtos.MeResponse>> verify(@Valid @RequestBody AuthDtos.VerifyOtpRequest request,
                                                                   HttpServletResponse response) {
        return ResponseBuilder.ok("Account verified", authService.verifyOtp(request, response));
    }

    @PostMapping("/resend-otp")
    public ResponseEntity<ApiResponse<Void>> resend(@Valid @RequestBody AuthDtos.EmailRequest request) {
        authService.resendOtp(request);
        return ResponseBuilder.ok("OTP resent", null);
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthDtos.MeResponse>> login(@Valid @RequestBody AuthDtos.LoginRequest request,
                                                                  HttpServletResponse response) {
        return ResponseBuilder.ok("Signed in", authService.login(request, response));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(HttpServletResponse response) {
        authService.logout(response);
        return ResponseBuilder.ok("Signed out", null);
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<AuthDtos.MeResponse>> me() {
        return ResponseBuilder.ok("Current user", authService.me());
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ApiResponse<Void>> forgot(@Valid @RequestBody AuthDtos.EmailRequest request) {
        authService.forgotPassword(request);
        return ResponseBuilder.ok("If the account is eligible, a reset link has been sent", null);
    }

    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponse<Void>> reset(@Valid @RequestBody AuthDtos.ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseBuilder.ok("Password reset successful", null);
    }

    @PutMapping("/password")
    public ResponseEntity<ApiResponse<Void>> updatePassword(@Valid @RequestBody AuthDtos.UpdatePasswordRequest request) {
        authService.updatePassword(request);
        return ResponseBuilder.ok("Password updated", null);
    }

    @PutMapping("/credentials")
    public ResponseEntity<ApiResponse<AuthDtos.MeResponse>> credentials(@Valid @RequestBody AuthDtos.UpdateCredentialsRequest request,
                                                                        HttpServletResponse response) {
        return ResponseBuilder.ok("Credentials updated", authService.updateCredentials(request, response));
    }
}
