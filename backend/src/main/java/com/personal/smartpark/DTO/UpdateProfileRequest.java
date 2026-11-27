package com.personal.smartpark.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * A customer may change only their display name. The phone number is fixed at registration (also enforced by a
 * database trigger), and email, role and status are not editable here. Any other JSON field is ignored.
 */
public record UpdateProfileRequest(@NotBlank(message = "Name is required") @Size(max = 100) String name) {
}
