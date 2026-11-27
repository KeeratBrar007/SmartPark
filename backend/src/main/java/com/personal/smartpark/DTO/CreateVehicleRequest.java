package com.personal.smartpark.DTO;

import com.personal.smartpark.model.VehicleType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Customer registers one of their own vehicles. The owner is always the logged-in customer. */
public record CreateVehicleRequest(
        @NotBlank(message = "Plate number is required")
        @Pattern(regexp = ValidationPatterns.PLATE, message = ValidationPatterns.PLATE_MESSAGE) String plateNumber,
        @NotBlank(message = "Model is required") @Size(max = 100) String model,
        @NotNull(message = "Vehicle type is required") VehicleType vehicleType) {
}
