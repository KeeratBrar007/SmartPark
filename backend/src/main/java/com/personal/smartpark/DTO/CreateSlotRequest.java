package com.personal.smartpark.DTO;

import com.personal.smartpark.model.VehicleType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** New slots always start AVAILABLE; status is never taken from this payload. */
public record CreateSlotRequest(
        @NotBlank(message = "Code is required")
        @Pattern(regexp = "^[A-Za-z0-9-]{1,20}$", message = "Code may only contain letters, digits and dashes (max 20)") String code,
        @NotBlank(message = "Zone is required") @Size(max = 50) String zone,
        @NotNull(message = "Slot type is required") VehicleType slotType,
        @Positive Long staffId) {
}
