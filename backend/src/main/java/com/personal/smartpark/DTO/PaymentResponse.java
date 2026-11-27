package com.personal.smartpark.DTO;

import java.math.BigDecimal;
import java.time.Instant;

import com.personal.smartpark.model.ParkingSession;
import com.personal.smartpark.model.Payment;
import com.personal.smartpark.model.PaymentMethod;
import com.personal.smartpark.model.PaymentStatus;

public record PaymentResponse(
        Long id,
        Long sessionId,
        String ticketNumber,
        String plateNumber,
        BigDecimal amount,
        Integer billedHours,
        BigDecimal hourlyRate,
        PaymentMethod method,
        PaymentStatus status,
        Instant paidAt) {

    /** {@code session} must be loaded (vehicle fetched) by the caller. */
    public static PaymentResponse from(Payment p, ParkingSession session) {
        return new PaymentResponse(p.getId(), session.getId(), session.getTicketNumber(),
                session.getVehicle().getPlateNumber(), p.getAmount(), p.getBilledHours(), p.getHourlyRate(),
                p.getMethod(), p.getStatus(), p.getPaidAt());
    }

    public static PaymentResponse from(Payment p) {
        return from(p, p.getSession());
    }
}
