package com.uet.lms;

import com.uet.lms.dto.AuthDtos;
import com.uet.lms.exception.BadRequestException;
import com.uet.lms.exception.ConflictException;
import com.uet.lms.exception.ForbiddenException;
import com.uet.lms.exception.UnauthorizedException;
import com.uet.lms.model.Role;
import com.uet.lms.model.User;
import com.uet.lms.repository.UserRepository;
import com.uet.lms.security.CookieService;
import com.uet.lms.security.JwtService;
import com.uet.lms.service.AuthService;
import com.uet.lms.service.EmailService;
import com.uet.lms.service.SubscriptionService;
import com.uet.lms.service.SystemStateService;
import com.uet.lms.util.ActivityLogger;
import com.uet.lms.util.TokenHasher;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock UserRepository userRepository;
    @Mock TokenHasher tokenHasher;
    @Mock EmailService emailService;
    @Mock JwtService jwtService;
    @Mock CookieService cookieService;
    @Mock SystemStateService systemStateService;
    @Mock SubscriptionService subscriptionService;
    @Mock ActivityLogger activityLogger;
    @Mock HttpServletResponse response;

    PasswordEncoder encoder = new BCryptPasswordEncoder(12);
    AuthService authService;

    @BeforeEach
    void setup() {
        authService = new AuthService(userRepository, encoder, tokenHasher, emailService, jwtService,
                cookieService, systemStateService, subscriptionService, activityLogger);
        ReflectionTestUtils.setField(authService, "frontendUrl", "http://localhost:5173");
    }

    @Test
    void selfRegistrationRequiresUniqueEmail() {
        AuthDtos.RegisterRequest req = new AuthDtos.RegisterRequest();
        req.setName("Ali");
        req.setEmail("ali@lms.com");
        req.setPassword("Pass@1234");
        when(userRepository.existsByEmailIgnoreCase("ali@lms.com")).thenReturn(true);
        assertThrows(ConflictException.class, () -> authService.register(req));
    }

    @Test
    void unverifiedAccountsCannotLogin() {
        User user = baseUser();
        user.setVerified(false);
        when(userRepository.findByEmailIgnoreCase("ali@lms.com")).thenReturn(Optional.of(user));
        AuthDtos.LoginRequest req = loginReq();
        assertThrows(ForbiddenException.class, () -> authService.login(req, response));
        verify(cookieService, never()).setToken(any(), any());
    }

    @Test
    void deactivatedAccountsCannotLogin() {
        User user = baseUser();
        user.setActive(false);
        when(userRepository.findByEmailIgnoreCase("ali@lms.com")).thenReturn(Optional.of(user));
        assertThrows(ForbiddenException.class, () -> authService.login(loginReq(), response));
    }

    @Test
    void badPasswordIsRejected() {
        when(userRepository.findByEmailIgnoreCase("ali@lms.com")).thenReturn(Optional.of(baseUser()));
        AuthDtos.LoginRequest req = loginReq();
        req.setPassword("Wrong@123");
        assertThrows(UnauthorizedException.class, () -> authService.login(req, response));
    }

    @Test
    void expiredOtpIsRejected() {
        User user = baseUser();
        user.setVerified(false);
        user.setOtpHash("hash");
        user.setOtpExpiresAt(Instant.now().minus(1, ChronoUnit.MINUTES));
        when(userRepository.findByEmailIgnoreCase("ali@lms.com")).thenReturn(Optional.of(user));
        AuthDtos.VerifyOtpRequest req = new AuthDtos.VerifyOtpRequest();
        req.setEmail("ali@lms.com");
        req.setOtp("123456");
        assertThrows(BadRequestException.class, () -> authService.verifyOtp(req, response));
    }

    @Test
    void resetRequiresMatchingConfirmation() {
        AuthDtos.ResetPasswordRequest req = new AuthDtos.ResetPasswordRequest();
        req.setToken("abc");
        req.setPassword("Pass@1234");
        req.setConfirmPassword("Other@123");
        assertThrows(BadRequestException.class, () -> authService.resetPassword(req));
    }

    private User baseUser() {
        return User.builder()
                .id("507f1f77bcf86cd799439011")
                .name("Ali")
                .email("ali@lms.com")
                .passwordHash(encoder.encode("Pass@1234"))
                .role(Role.USER)
                .verified(true)
                .active(true)
                .build();
    }

    private AuthDtos.LoginRequest loginReq() {
        AuthDtos.LoginRequest req = new AuthDtos.LoginRequest();
        req.setEmail("ali@lms.com");
        req.setPassword("Pass@1234");
        return req;
    }
}
