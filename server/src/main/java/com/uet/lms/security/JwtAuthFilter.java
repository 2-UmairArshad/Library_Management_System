package com.uet.lms.security;

import com.uet.lms.dto.ApiResponse;
import com.uet.lms.model.User;
import com.uet.lms.repository.UserRepository;
import com.uet.lms.service.SystemStateService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;

@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final SystemStateService systemStateService;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String token = readCookie(request);
        boolean publicPath = isPublic(request);
        if (token == null || token.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }
        try {
            Claims claims = jwtService.parse(token);
            Number epochClaim = claims.get("epoch", Number.class);
            long tokenEpoch = epochClaim == null ? -1 : epochClaim.longValue();
            if (tokenEpoch != systemStateService.currentEpoch()) {
                if (publicPath) {
                    filterChain.doFilter(request, response);
                    return;
                }
                writeUnauthorized(response, "Session expired. Please sign in again.");
                return;
            }
            User user = userRepository.findById(claims.getSubject()).orElse(null);
            if (user == null || !user.isActive() || !user.isVerified()) {
                if (publicPath) {
                    filterChain.doFilter(request, response);
                    return;
                }
                writeUnauthorized(response, "Account is not allowed to access this resource");
                return;
            }
            AuthUser principal = new AuthUser(user.getId(), user.getName(), user.getEmail(),
                    user.getRole(), user.isActive(), user.isVerified());
            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
            SecurityContextHolder.getContext().setAuthentication(authentication);
            filterChain.doFilter(request, response);
        } catch (Exception ex) {
            if (publicPath) {
                filterChain.doFilter(request, response);
                return;
            }
            writeUnauthorized(response, "Invalid or expired session");
        }
    }

    private boolean isPublic(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/api/v1/auth/register")
                || path.startsWith("/api/v1/auth/verify-otp")
                || path.startsWith("/api/v1/auth/resend-otp")
                || path.startsWith("/api/v1/auth/login")
                || path.startsWith("/api/v1/auth/forgot-password")
                || path.startsWith("/api/v1/auth/reset-password");
    }

    private String readCookie(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return null;
        }
        return Arrays.stream(request.getCookies())
                .filter(c -> "token".equals(c.getName()))
                .map(Cookie::getValue)
                .findFirst()
                .orElse(null);
    }

    private void writeUnauthorized(HttpServletResponse response, String message) throws IOException {
        SecurityContextHolder.clearContext();
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), ApiResponse.fail(message));
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/swagger-ui") || path.startsWith("/v3/api-docs");
    }
}
