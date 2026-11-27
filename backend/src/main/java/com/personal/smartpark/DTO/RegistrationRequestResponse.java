package com.personal.smartpark.DTO;

import java.time.Instant;

import com.personal.smartpark.model.AccountStatus;
import com.personal.smartpark.model.OperatorProfile;
import com.personal.smartpark.model.RegistrationRequest;
import com.personal.smartpark.model.RequestStatus;
import com.personal.smartpark.model.Role;
import com.personal.smartpark.model.Shift;

/** Admin view of a registration request, including the applicant and the submitted operator details. */
public record RegistrationRequestResponse(
        Long id,
        Long applicantId,
        String applicantName,
        String applicantEmail,
        String applicantPhone,
        AccountStatus applicantAccountStatus,
        Role requestedRole,
        RequestStatus status,
        Instant submittedAt,
        Instant reviewedAt,
        Long reviewedById,
        String reviewedByName,
        String rejectionReason,
        String employeeId,
        Shift shift) {

    public static RegistrationRequestResponse from(RegistrationRequest r, OperatorProfile profile) {
        return new RegistrationRequestResponse(r.getId(), r.getUser().getId(), r.getUser().getName(),
                r.getUser().getEmail(), r.getUser().getPhone(), r.getUser().getAccountStatus(), r.getRequestedRole(),
                r.getStatus(), r.getSubmittedAt(), r.getReviewedAt(),
                r.getReviewedBy() == null ? null : r.getReviewedBy().getId(),
                r.getReviewedBy() == null ? null : r.getReviewedBy().getName(), r.getRejectionReason(),
                profile == null ? null : profile.getEmployeeId(), profile == null ? null : profile.getShift());
    }
}
