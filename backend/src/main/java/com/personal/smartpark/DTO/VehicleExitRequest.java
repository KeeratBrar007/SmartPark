package com.personal.smartpark.DTO;

import com.personal.smartpark.model.PaymentMethod;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** Gate exit. The amount is never accepted from the client: the server computes it from the tariff. */
public record VehicleExitRequest(
        @NotBlank(message = "Plate number is required")
        @Pattern(regexp = ValidationPatterns.PLATE, message = ValidationPatterns.PLATE_MESSAGE) String plateNumber,
        @NotNull(message = "Payment method is required") PaymentMethod paymentMethod) {
}
