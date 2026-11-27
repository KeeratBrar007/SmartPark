package com.personal.smartpark.DTO;

import java.time.Instant;

import com.personal.smartpark.model.ParkingQueueEntry;
import com.personal.smartpark.model.QueueStatus;
import com.personal.smartpark.model.VehicleType;

/** One vehicle on the waiting list. {@code position} is 1-based within its vehicle type. */
public record QueueEntryResponse(
        Long id,
        Long vehicleId,
        String plateNumber,
        String model,
        VehicleType vehicleType,
        String ownerName,
        String ownerPhone,
        QueueStatus status,
        int position,
        Instant requestedAt) {

    /** {@code q} must have its vehicle fetched. */
    public static QueueEntryResponse from(ParkingQueueEntry q, int position) {
        return new QueueEntryResponse(q.getId(), q.getVehicle().getId(), q.getVehicle().getPlateNumber(),
                q.getVehicle().getModel(), q.getVehicleType(), q.getVehicle().getOwnerName(),
                q.getVehicle().getOwnerPhone(), q.getStatus(), position, q.getRequestedAt());
    }
}
