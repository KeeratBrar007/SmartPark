package com.personal.smartpark.DTO;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.personal.smartpark.model.ParkingSession;
import com.personal.smartpark.model.SessionStatus;
import com.personal.smartpark.model.VehicleType;

/** One parking visit (the "ticket"). {@code payment} is present once the vehicle has exited. */
public record SessionResponse(
        Long id,
        String ticketNumber,
        Long vehicleId,
        String plateNumber,
        String model,
        VehicleType vehicleType,
        String ownerName,
        Long slotId,
        String slotCode,
        String zone,
        Instant entryTime,
        Instant exitTime,
        SessionStatus status,
        @JsonInclude(JsonInclude.Include.NON_NULL) PaymentResponse payment) {

    /** {@code s} must have vehicle and slot fetched. */
    public static SessionResponse from(ParkingSession s, PaymentResponse payment) {
        return new SessionResponse(s.getId(), s.getTicketNumber(), s.getVehicle().getId(),
                s.getVehicle().getPlateNumber(), s.getVehicle().getModel(), s.getVehicle().getVehicleType(),
                s.getVehicle().getOwnerName(), s.getSlot().getId(), s.getSlot().getCode(), s.getSlot().getZone(),
                s.getEntryTime(), s.getExitTime(), s.getStatus(), payment);
    }
}
