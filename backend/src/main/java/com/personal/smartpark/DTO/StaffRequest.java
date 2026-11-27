package com.personal.smartpark.DTO;

import com.personal.smartpark.model.StaffPosition;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Create or update a roster entry. {@code active} defaults to true when omitted. */
public record StaffRequest(
        @NotBlank(message = "Name is required") @Size(max = 100) String name,
        @NotNull(message = "Position is required") StaffPosition position,
        @Pattern(regexp = ValidationPatterns.PHONE, message = ValidationPatterns.PHONE_MESSAGE) String phone,
        Boolean active) {
}
