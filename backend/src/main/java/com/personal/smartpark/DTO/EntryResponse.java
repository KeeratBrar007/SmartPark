package com.personal.smartpark.DTO;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * outcome = PARKED -> HTTP 201, {@code session} holds the issued ticket.
 * outcome = QUEUED -> HTTP 202, {@code queueEntry} holds the vehicle's place on the waiting list.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EntryResponse(String outcome, String message, SessionResponse session, QueueEntryResponse queueEntry) {

    public static EntryResponse parked(SessionResponse session) {
        return new EntryResponse("PARKED",
                "Ticket " + session.ticketNumber() + " issued for slot " + session.slotCode(), session, null);
    }

    public static EntryResponse queued(QueueEntryResponse entry, String reason) {
        return new EntryResponse("QUEUED", reason + " " + entry.plateNumber() + " is #" + entry.position()
                + " on the " + entry.vehicleType().name().toLowerCase() + " waiting list.", null, entry);
    }

    @JsonIgnore
    public boolean isParked() {
        return "PARKED".equals(outcome);
    }
}
