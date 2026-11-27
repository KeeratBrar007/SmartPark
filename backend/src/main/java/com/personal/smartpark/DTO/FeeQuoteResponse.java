package com.personal.smartpark.DTO;

import java.math.BigDecimal;
import java.time.Instant;

import com.personal.smartpark.model.VehicleType;

/** What the vehicle would pay if it exited now. Informational: the exit call recomputes it. */
public record FeeQuoteResponse(
        Long sessionId,
        String ticketNumber,
        String plateNumber,
        VehicleType vehicleType,
        Instant entryTime,
        Instant quotedAt,
        int billedHours,
        BigDecimal hourlyRate,
        BigDecimal amount) {
}
