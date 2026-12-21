package com.uet.lms.util;

import com.uet.lms.exception.BadRequestException;

import java.math.BigDecimal;
import java.util.regex.Pattern;

public final class ValidationHelper {
    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private ValidationHelper() {}

    public static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new BadRequestException(field + " is required");
        }
        return value.trim();
    }

    public static String normalizeEmail(String email) {
        String value = requireText(email, "Email").toLowerCase();
        if (!EMAIL.matcher(value).matches()) {
            throw new BadRequestException("Invalid email format");
        }
        return value;
    }

    public static void requirePassword(String password) {
        if (password == null || password.length() < 8 || password.length() > 16) {
            throw new BadRequestException("Password must be 8 to 16 characters");
        }
    }

    public static void requireMatch(String password, String confirm) {
        if (password == null || !password.equals(confirm)) {
            throw new BadRequestException("Password and confirmation do not match");
        }
    }

    public static void requireCondition(Integer level) {
        if (level == null || level < 1 || level > 4) {
            throw new BadRequestException("Condition level must be an integer from 1 to 4");
        }
    }

    public static void requireNonNegative(BigDecimal value, String field) {
        if (value == null || value.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException(field + " must be greater than or equal to 0");
        }
    }

    public static void requirePositiveInt(Integer value, String field) {
        if (value == null || value <= 0) {
            throw new BadRequestException(field + " must be an integer greater than 0");
        }
    }

    public static String normalizeKey(String value) {
        return requireText(value, "Value").toLowerCase().replaceAll("\\s+", " ");
    }

    public static int clampPage(Integer page) {
        return page == null || page < 0 ? 0 : page;
    }

    public static int clampSize(Integer size) {
        if (size == null || size < 1) {
            return 10;
        }
        return Math.min(size, 100);
    }
}
