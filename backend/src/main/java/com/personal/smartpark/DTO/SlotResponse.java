package com.personal.smartpark.DTO;

import java.time.Instant;

import com.personal.smartpark.model.ParkingSession;
import com.personal.smartpark.model.ParkingSlot;
import com.personal.smartpark.model.SlotStatus;
import com.personal.smartpark.model.VehicleType;

/** A slot plus, when occupied, the plate and ticket currently parked in it. */
public record SlotResponse(
        Long id,
        String code,
        String zone,
        VehicleType slotType,
        SlotStatus status,
        Long staffId,
        String staffName,
        String currentPlate,
        String currentTicket,
        Instant occupiedSince) {

    public static SlotResponse from(ParkingSlot s, ParkingSession active) {
        return new SlotResponse(s.getId(), s.getCode(), s.getZone(), s.getSlotType(), s.getStatus(),
                s.getStaff() == null ? null : s.getStaff().getId(),
                s.getStaff() == null ? null : s.getStaff().getName(),
                active == null ? null : active.getVehicle().getPlateNumber(),
                active == null ? null : active.getTicketNumber(),
                active == null ? null : active.getEntryTime());
    }
}
