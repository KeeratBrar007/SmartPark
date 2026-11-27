package com.personal.smartpark.DTO;

import java.time.Instant;

import com.personal.smartpark.model.StaffMember;
import com.personal.smartpark.model.StaffPosition;

public record StaffResponse(Long id, String name, StaffPosition position, String phone, boolean active,
        long assignedSlots, Instant createdAt) {

    public static StaffResponse from(StaffMember s, long assignedSlots) {
        return new StaffResponse(s.getId(), s.getName(), s.getPosition(), s.getPhone(), s.isActive(), assignedSlots,
                s.getCreatedAt());
    }
}
