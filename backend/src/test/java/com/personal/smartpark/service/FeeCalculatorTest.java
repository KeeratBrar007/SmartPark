package com.personal.smartpark.service;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Pure unit test: no Spring context and no database. */
class FeeCalculatorTest {

    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");

    @Test
    void minimumIsOneHour() {
        assertThat(FeeCalculator.billedHours(T0, T0)).isEqualTo(1);
        assertThat(FeeCalculator.billedHours(T0, T0.plusSeconds(59))).isEqualTo(1);
        assertThat(FeeCalculator.billedHours(T0, T0.plusSeconds(3600))).isEqualTo(1);
    }

    @Test
    void everyStartedHourIsCharged() {
        assertThat(FeeCalculator.billedHours(T0, T0.plusSeconds(3601))).isEqualTo(2);
        assertThat(FeeCalculator.billedHours(T0, T0.plusSeconds(5 * 3600))).isEqualTo(5);
    }

    @Test
    void exitBeforeEntryIsTreatedAsOneHour() {
        assertThat(FeeCalculator.billedHours(T0, T0.minusSeconds(10))).isEqualTo(1);
    }

    @Test
    void amountIsRateTimesHoursWithTwoDecimals() {
        assertThat(FeeCalculator.amount(3, new BigDecimal("50"))).isEqualByComparingTo("150.00");
        assertThat(FeeCalculator.amount(3, new BigDecimal("50")).scale()).isEqualTo(2);
    }
}
