package com.personal.smartpark.DTO;

import java.time.Instant;

import com.personal.smartpark.model.Vehicle;
import com.personal.smartpark.model.VehicleType;

/** {@code queuePosition} is set (1-based, per type) while the vehicle is on the waiting list, otherwise null. */
public record VehicleResponse(
        Long id,
        String plateNumber,
        String model,
        VehicleType vehicleType,
        Long ownerUserId,
        String ownerName,
        String ownerPhone,
        boolean parked,
        Integer queuePosition,
        Instant createdAt) {

    public static VehicleResponse from(Vehicle v, boolean parked, Integer queuePosition) {
        return new VehicleResponse(v.getId(), v.getPlateNumber(), v.getModel(), v.getVehicleType(),
                v.getOwner() == null ? null : v.getOwner().getId(), v.getOwnerName(), v.getOwnerPhone(), parked,
                queuePosition, v.getCreatedAt());
    }
}
