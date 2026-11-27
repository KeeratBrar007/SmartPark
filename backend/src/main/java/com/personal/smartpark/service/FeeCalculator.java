package com.personal.smartpark.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;

/**
 * Pure billing rule (same as the original system): every started hour is charged, minimum one hour.
 * Kept free of Spring so it can be unit-tested directly.
 */
public final class FeeCalculator {

    private FeeCalculator() {
    }

    public static int billedHours(Instant entry, Instant exit) {
        if (entry == null || exit == null) {
            throw new IllegalArgumentException("entry and exit are required");
        }
        long seconds = Math.max(0, Duration.between(entry, exit).getSeconds());
        long hours = (seconds + 3599) / 3600; // ceiling
        return (int) Math.max(1, Math.min(hours, Integer.MAX_VALUE));
    }

    public static BigDecimal amount(int billedHours, BigDecimal hourlyRate) {
        return hourlyRate.multiply(BigDecimal.valueOf(billedHours)).setScale(2, RoundingMode.HALF_UP);
    }
}
