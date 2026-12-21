package com.uet.lms.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum PlanType {
    BASIC(3, 2, 365),
    STANDARD(6, 4, 365),
    PREMIUM(12, 8, 365);

    private final int borrowLimit;
    private final int reservationLimit;
    private final int durationDays;
}
