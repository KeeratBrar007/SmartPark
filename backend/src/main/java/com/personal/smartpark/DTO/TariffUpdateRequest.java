package com.personal.smartpark.DTO;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

public record TariffUpdateRequest(
        @NotNull(message = "Hourly rate is required")
        @DecimalMin(value = "1.00", message = "Hourly rate must be at least 1.00")
        @DecimalMax(value = "100000.00", message = "Hourly rate is too high")
        @Digits(integer = 8, fraction = 2) BigDecimal hourlyRate) {
}
