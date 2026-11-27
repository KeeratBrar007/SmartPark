package com.personal.smartpark.DTO;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Gate entry. The gate keeper does not type any vehicle details: they pick one of the vehicles customers have
 * registered ({@code vehicleId}). {@code slotId} is optional; without it the first free slot of the vehicle's
 * type is used. If no slot is free (or other vehicles of that type are already waiting), the vehicle joins the
 * waiting list instead.
 */
public record VehicleEntryRequest(
        @NotNull(message = "Choose a registered vehicle") @Positive Long vehicleId,
        @Positive Long slotId) {
}
