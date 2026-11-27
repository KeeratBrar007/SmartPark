package com.personal.smartpark.DTO;

import com.personal.smartpark.model.VehicleType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** staffId = null unassigns the slot. The type cannot change while a vehicle is parked in it. */
public record UpdateSlotRequest(
        @NotBlank(message = "Zone is required") @Size(max = 50) String zone,
        @NotNull(message = "Slot type is required") VehicleType slotType,
        @Positive Long staffId) {
}
