package com.uet.lms.util;

import com.uet.lms.exception.BadRequestException;
import org.bson.types.ObjectId;

public final class IdValidator {
    private IdValidator() {}

    public static String requireObjectId(String id, String field) {
        if (id == null || id.isBlank() || !ObjectId.isValid(id)) {
            throw new BadRequestException("Invalid " + field);
        }
        return id;
    }

    public static boolean isObjectId(String id) {
        return id != null && ObjectId.isValid(id);
    }
}
