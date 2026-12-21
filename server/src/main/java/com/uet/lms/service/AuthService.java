package com.uet.lms.service;

import com.uet.lms.dto.AuthDtos;
import com.uet.lms.exception.BadRequestException;
import com.uet.lms.exception.ConflictException;
import com.uet.lms.exception.ForbiddenException;
import com.uet.lms.exception.NotFoundException;
import com.uet.lms.exception.UnauthorizedException;
import com.uet.lms.model.ActivityModule;
import com.uet.lms.model.Role;
import com.uet.lms.model.User;
import com.uet.lms.repository.UserRepository;
import com.uet.lms.security.AuthUser;
import com.uet.lms.security.CookieService;
import com.uet.lms.security.JwtService;
import com.uet.lms.security.SecurityUtils;
import com.uet.lms.util.ActivityLogger;
import com.uet.lms.util.TokenHasher;
import com.uet.lms.util.ValidationHelper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenHasher tokenHasher;
    private final EmailService emailService;
    private final JwtService jwtService;
    private final CookieService cookieService;
    private final SystemStateService systemStateService;
    private final SubscriptionService subscriptionService;
    private final ActivityLogger activityLogger;
    private final SecureRandom random = new SecureRandom();

    @Value("${lms.frontend-url}")
    private String frontendUrl;

    public void register(AuthDtos.RegisterRequest request) {
        String name = ValidationHelper.requireText(request.getName(), "Name");
        String email = ValidationHelper.normalizeEmail(request.getEmail());
        ValidationHelper.requirePassword(request.getPassword());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An account with this email already exists");
        }
        String otp = generateOtp();
        User user = User.builder()
                .name(name)
                .email(email)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .role(Role.USER)
                .verified(false)
                .active(true)
                .otpHash(tokenHasher.hash(otp))
                .otpExpiresAt(Instant.now().plus(15, ChronoUnit.MINUTES))
                .createdAt(Instant.now())
                .build();
        userRepository.save(user);
        emailService.sendOtp(email, otp);
        activityLogger.success(ActivityModule.AUTH, "REGISTER", user, List.of(user.getId()),
                "Registered unverified account " + email);
    }

    public AuthDtos.MeResponse verifyOtp(AuthDtos.VerifyOtpRequest request, HttpServletResponse response) {
        String email = ValidationHelper.normalizeEmail(request.getEmail());
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new NotFoundException("Account not found"));
        if (user.isVerified()) {
            throw new BadRequestException("Account is already verified");
        }
        if (user.getOtpExpiresAt() == null || user.getOtpExpiresAt().isBefore(Instant.now())
                || !tokenHasher.matches(request.getOtp(), user.getOtpHash())) {
            activityLogger.failed(ActivityModule.AUTH, "VERIFY_OTP", user, List.of(user.getId()), "Invalid or expired OTP");
            throw new BadRequestException("Invalid or expired OTP");
        }
        user.setVerified(true);
        user.setOtpHash(null);
        user.setOtpExpiresAt(null);
        userRepository.save(user);
        subscriptionService.createDefault(user.getId());
        issueCookie(user, response);
        activityLogger.success(ActivityModule.AUTH, "VERIFY_OTP", user, List.of(user.getId()), "Verified and signed in");
        return toMe(user);
    }

    public void resendOtp(AuthDtos.EmailRequest request) {
        String email = ValidationHelper.normalizeEmail(request.getEmail());
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new NotFoundException("Account not found"));
        if (user.isVerified()) {
            throw new BadRequestException("Account is already verified");
        }
        String otp = generateOtp();
        user.setOtpHash(tokenHasher.hash(otp));
        user.setOtpExpiresAt(Instant.now().plus(15, ChronoUnit.MINUTES));
        userRepository.save(user);
        emailService.sendOtp(email, otp);
        activityLogger.success(ActivityModule.AUTH, "RESEND_OTP", user, List.of(user.getId()), "OTP resent");
    }

    public AuthDtos.MeResponse login(AuthDtos.LoginRequest request, HttpServletResponse response) {
        String email = ValidationHelper.normalizeEmail(request.getEmail());
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            activityLogger.failed(ActivityModule.AUTH, "LOGIN", user, List.of(user.getId()), "Bad password");
            throw new UnauthorizedException("Invalid email or password");
        }
        if (!user.isVerified()) {
            throw new ForbiddenException("Account is not verified");
        }
        if (!user.isActive()) {
            throw new ForbiddenException("Account is deactivated");
        }
        issueCookie(user, response);
        activityLogger.success(ActivityModule.AUTH, "LOGIN", user, List.of(user.getId()), "Signed in");
        return toMe(user);
    }

    public void logout(HttpServletResponse response) {
        AuthUser actor = null;
        try {
            actor = SecurityUtils.currentUser();
        } catch (Exception ignored) {
        }
        cookieService.clear(response);
        if (actor != null) {
            activityLogger.success(ActivityModule.AUTH, "LOGOUT", actor, List.of(actor.getId()), "Signed out");
        }
    }

    public AuthDtos.MeResponse me() {
        AuthUser actor = SecurityUtils.currentUser();
        User user = userRepository.findById(actor.getId()).orElseThrow(() -> new UnauthorizedException("Authentication required"));
        return toMe(user);
    }

    public void forgotPassword(AuthDtos.EmailRequest request) {
        String email = ValidationHelper.normalizeEmail(request.getEmail());
        userRepository.findByEmailIgnoreCase(email).ifPresent(user -> {
            if (!user.isVerified()) {
                return;
            }
            String token = UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
            user.setResetTokenHash(tokenHasher.hash(token));
            user.setResetTokenExpiresAt(Instant.now().plus(30, ChronoUnit.MINUTES));
            userRepository.save(user);
            emailService.sendReset(email, frontendUrl + "/reset-password?token=" + token);
            activityLogger.success(ActivityModule.AUTH, "FORGOT_PASSWORD", user, List.of(user.getId()), "Reset email issued");
        });
    }

    public void resetPassword(AuthDtos.ResetPasswordRequest request) {
        ValidationHelper.requirePassword(request.getPassword());
        ValidationHelper.requireMatch(request.getPassword(), request.getConfirmPassword());
        User match = userRepository.findAll().stream()
                .filter(u -> u.getResetTokenHash() != null && tokenHasher.matches(request.getToken(), u.getResetTokenHash()))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Invalid or expired reset token"));
        if (match.getResetTokenExpiresAt() == null || match.getResetTokenExpiresAt().isBefore(Instant.now())) {
            throw new BadRequestException("Invalid or expired reset token");
        }
        match.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        match.setResetTokenHash(null);
        match.setResetTokenExpiresAt(null);
        userRepository.save(match);
        activityLogger.success(ActivityModule.AUTH, "RESET_PASSWORD", match, List.of(match.getId()), "Password reset");
    }

    public void updatePassword(AuthDtos.UpdatePasswordRequest request) {
        AuthUser actor = SecurityUtils.currentUser();
        User user = userRepository.findById(actor.getId()).orElseThrow(() -> new NotFoundException("User not found"));
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Current password is incorrect");
        }
        ValidationHelper.requirePassword(request.getNewPassword());
        ValidationHelper.requireMatch(request.getNewPassword(), request.getConfirmPassword());
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        activityLogger.success(ActivityModule.AUTH, "UPDATE_PASSWORD", actor, List.of(user.getId()), "Password updated");
    }

    public AuthDtos.MeResponse updateCredentials(AuthDtos.UpdateCredentialsRequest request, HttpServletResponse response) {
        AuthUser actor = SecurityUtils.currentUser();
        User user = userRepository.findById(actor.getId()).orElseThrow(() -> new NotFoundException("User not found"));
        user.setName(ValidationHelper.requireText(request.getName(), "Name"));
        String email = ValidationHelper.normalizeEmail(request.getEmail());
        if (!email.equalsIgnoreCase(user.getEmail()) && userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Email is already in use");
        }
        user.setEmail(email);
        if (request.getNewPassword() != null && !request.getNewPassword().isBlank()) {
            if (request.getCurrentPassword() == null
                    || !passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
                throw new BadRequestException("Current password is incorrect");
            }
            ValidationHelper.requirePassword(request.getNewPassword());
            ValidationHelper.requireMatch(request.getNewPassword(), request.getConfirmPassword());
            user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        }
        userRepository.save(user);
        issueCookie(user, response);
        activityLogger.success(ActivityModule.USER, "UPDATE_CREDENTIALS", actor, List.of(user.getId()), "Credentials updated");
        return toMe(user);
    }

    public int cleanupExpiredTokens() {
        Instant now = Instant.now();
        int count = 0;
        for (User user : userRepository.findAll()) {
            boolean dirty = false;
            if (user.getOtpExpiresAt() != null && user.getOtpExpiresAt().isBefore(now)) {
                user.setOtpHash(null);
                user.setOtpExpiresAt(null);
                dirty = true;
            }
            if (user.getResetTokenExpiresAt() != null && user.getResetTokenExpiresAt().isBefore(now)) {
                user.setResetTokenHash(null);
                user.setResetTokenExpiresAt(null);
                dirty = true;
            }
            if (dirty) {
                userRepository.save(user);
                count++;
            }
        }
        return count;
    }

    private void issueCookie(User user, HttpServletResponse response) {
        String token = jwtService.createToken(user.getId(), user.getRole().name(), systemStateService.currentEpoch());
        cookieService.setToken(response, token);
    }

    private String generateOtp() {
        return String.format("%06d", random.nextInt(1_000_000));
    }

    public AuthDtos.MeResponse toMe(User user) {
        AuthDtos.MeResponse me = new AuthDtos.MeResponse();
        me.setId(user.getId());
        me.setName(user.getName());
        me.setEmail(user.getEmail());
        me.setRole(user.getRole());
        me.setVerified(user.isVerified());
        me.setActive(user.isActive());
        return me;
    }
}
