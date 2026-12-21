package com.uet.lms;

import com.uet.lms.exception.BadRequestException;
import com.uet.lms.util.IdValidator;
import com.uet.lms.util.ValidationHelper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ValidationHelperTest {
    @Test
    void emailFormatIsValidated() {
        assertEquals("user@lms.com", ValidationHelper.normalizeEmail("User@Lms.com"));
        assertThrows(BadRequestException.class, () -> ValidationHelper.normalizeEmail("not-an-email"));
    }

    @Test
    void passwordMustBeEightToSixteen() {
        assertThrows(BadRequestException.class, () -> ValidationHelper.requirePassword("short"));
        assertThrows(BadRequestException.class, () -> ValidationHelper.requirePassword("this-password-is-way-too-long"));
        assertDoesNotThrow(() -> ValidationHelper.requirePassword("Pass@1234"));
    }

    @Test
    void passwordConfirmationMustMatch() {
        assertThrows(BadRequestException.class, () -> ValidationHelper.requireMatch("Pass@1234", "Other@123"));
    }

    @Test
    void conditionMustBeOneToFour() {
        assertThrows(BadRequestException.class, () -> ValidationHelper.requireCondition(5));
        assertDoesNotThrow(() -> ValidationHelper.requireCondition(4));
    }

    @Test
    void priceCannotBeNegative() {
        assertThrows(BadRequestException.class, () -> ValidationHelper.requireNonNegative(new BigDecimal("-1"), "Price"));
    }

    @Test
    void objectIdMustBeValid() {
        assertThrows(BadRequestException.class, () -> IdValidator.requireObjectId("bad", "id"));
        assertDoesNotThrow(() -> IdValidator.requireObjectId("507f1f77bcf86cd799439011", "id"));
    }
}
