package com.personal.smartpark.DTO;

import com.personal.smartpark.model.Shift;
import com.personal.smartpark.validation.StrongPassword;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Public registration payload. There is deliberately no status/grantedRole/id field:
 * unknown JSON properties are ignored, so they can never be mass-assigned.
 * {@code role} is only a *request* (CUSTOMER or OPERATOR); ADMIN is rejected by the server.
 */
public record RegisterRequest(
        @NotBlank(message = "Name is required") @Size(max = 100) String name,
        @NotBlank(message = "Email is required")
        @Size(max = 254)
        @Pattern(regexp = "^[A-Za-z0-9._%+'-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$", message = "Email is not valid") String email,
        @NotBlank(message = "Password is required") @StrongPassword String password,
        @NotBlank(message = "Phone is required")
        @Pattern(regexp = "^\\+?[0-9]{7,15}$", message = "Phone must be 7-15 digits, optionally starting with +") String phone,
        @NotBlank(message = "Role is required") String role,
        // Operator application details (required when role = OPERATOR, ignored for CUSTOMER)
        @Size(max = 50)
        @Pattern(regexp = "^[A-Za-z0-9-]*$", message = "Employee ID may only contain letters, digits and dashes") String employeeId,
        Shift shift) {

    @Override
    public String toString() {
        return "RegisterRequest[redacted]";
    }
}
