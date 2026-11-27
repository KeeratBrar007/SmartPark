package com.personal.smartpark.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.personal.smartpark.DTO.RegisterRequest;
import com.personal.smartpark.DTO.RegisterResponse;
import com.personal.smartpark.DTO.RegistrationRequestResponse;
import com.personal.smartpark.DTO.RegistrationStatusResponse;
import com.personal.smartpark.exception.ApiException;
import com.personal.smartpark.model.AccountStatus;
import com.personal.smartpark.model.AuditAction;
import com.personal.smartpark.model.OperatorProfile;
import com.personal.smartpark.model.RegistrationRequest;
import com.personal.smartpark.model.RequestStatus;
import com.personal.smartpark.model.Role;
import com.personal.smartpark.model.Users;
import com.personal.smartpark.repo.OperatorProfileRepo;
import com.personal.smartpark.repo.RegistrationRequestRepo;
import com.personal.smartpark.repo.UserRepo;

/**
 * Operator registration lifecycle:
 * submitted (persisted PENDING_APPROVAL) -> admin approves or rejects (updates the SAME rows, in one transaction).
 */
@Service
public class RegistrationService {

    /**
     * Approval policy: the only roles an admin may grant through a registration request.
     * ADMIN is intentionally absent; adding a future role here is a deliberate, reviewed change.
     */
    static final Set<Role> APPROVABLE_ROLES = Set.of(Role.OPERATOR);

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepo userRepo;
    private final OperatorProfileRepo operatorProfileRepo;
    private final RegistrationRequestRepo requestRepo;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public RegistrationService(UserRepo userRepo, OperatorProfileRepo operatorProfileRepo,
            RegistrationRequestRepo requestRepo, PasswordEncoder passwordEncoder, AuditService auditService) {
        this.userRepo = userRepo;
        this.operatorProfileRepo = operatorProfileRepo;
        this.requestRepo = requestRepo;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    // ------------------------------------------------------------------ submission

    @Transactional
    public RegisterResponse submitOperatorApplication(RegisterRequest req) {
        Map<String, String> missing = new LinkedHashMap<>();
        if (InputNormalizer.blankToNull(req.employeeId()) == null) {
            missing.put("employeeId", "Employee ID is required for operator registration");
        }
        if (req.shift() == null) {
            missing.put("shift", "Shift is required for operator registration");
        }
        if (!missing.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "One or more fields are invalid", missing);
        }

        String email = InputNormalizer.email(req.email());
        Users existing = userRepo.findByEmail(email).orElse(null);
        if (existing != null) {
            if (requestRepo.existsByUserIdAndStatus(existing.getId(), RequestStatus.PENDING_APPROVAL)) {
                throw ApiException.conflict("REGISTRATION_ALREADY_PENDING",
                        "A registration request for this email is already awaiting approval");
            }
            throw ApiException.conflict("EMAIL_ALREADY_REGISTERED", "This email is already registered");
        }
        String employeeId = InputNormalizer.code(req.employeeId());
        if (operatorProfileRepo.existsByEmployeeId(employeeId)) {
            throw ApiException.conflict("EMPLOYEE_ID_ALREADY_REGISTERED", "This employee ID is already registered");
        }

        // 1. Account exists but is inert: PENDING_APPROVAL accounts cannot log in or hold any privileged role.
        Users user = new Users();
        user.setName(InputNormalizer.text(req.name()));
        user.setEmail(email);
        user.setPhone(InputNormalizer.text(req.phone()));
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setGrantedRole(Role.CUSTOMER); // least-privilege placeholder; OPERATOR is only granted on approval
        user.setAccountStatus(AccountStatus.PENDING_APPROVAL);
        userRepo.saveAndFlush(user);

        // 2. Operator details are stored now and reviewed by the admin.
        OperatorProfile profile = new OperatorProfile();
        profile.setUser(user);
        profile.setEmployeeId(employeeId);
        profile.setShift(req.shift());
        operatorProfileRepo.save(profile);

        // 3. The request itself is persisted NOW, before any approval.
        String reference = newReference();
        RegistrationRequest request = new RegistrationRequest();
        request.setUser(user);
        request.setRequestedRole(Role.OPERATOR);
        request.setStatus(RequestStatus.PENDING_APPROVAL);
        request.setStatusTokenHash(hash(reference));
        request.setSubmittedAt(Instant.now());
        requestRepo.saveAndFlush(request);

        auditService.record(user.getId(), AuditAction.OPERATOR_REGISTRATION_SUBMITTED, "REGISTRATION_REQUEST",
                request.getId(), "requestedRole=OPERATOR");
        return RegisterResponse.pending(reference);
    }

    // ------------------------------------------------------------------ public status check

    /**
     * Looks up exactly one request by its secret reference (256-bit random, only the hash is stored).
     * Unknown/malformed references all produce the same 404, so nothing can be enumerated.
     */
    @Transactional(readOnly = true)
    public RegistrationStatusResponse getStatus(String reference) {
        if (reference == null || reference.isBlank() || reference.length() > 128) {
            throw notFoundReference();
        }
        return requestRepo.findByStatusTokenHash(hash(reference.trim()))
                .map(RegistrationStatusResponse::from)
                .orElseThrow(RegistrationService::notFoundReference);
    }

    private static ApiException notFoundReference() {
        return ApiException.notFound("REGISTRATION_NOT_FOUND", "No registration request matches that reference");
    }

    // ------------------------------------------------------------------ admin decisions

    @Transactional
    public RegistrationRequestResponse approve(Long requestId, Long adminId) {
        Users admin = requireActiveAdmin(adminId);
        RegistrationRequest request = requestRepo.findByIdForUpdate(requestId)
                .orElseThrow(() -> ApiException.notFound("REQUEST_NOT_FOUND", "Registration request not found"));
        Users applicant = guardDecision(request, admin);

        if (!APPROVABLE_ROLES.contains(request.getRequestedRole())) {
            throw ApiException.forbidden("ROLE_NOT_APPROVABLE", "This role cannot be granted through approval");
        }
        OperatorProfile profile = operatorProfileRepo.findByUserId(applicant.getId())
                .orElseThrow(() -> ApiException.conflict("OPERATOR_PROFILE_MISSING",
                        "The operator profile for this request is missing; nothing was changed"));

        request.setStatus(RequestStatus.APPROVED);
        request.setReviewedAt(Instant.now());
        request.setReviewedBy(admin);

        applicant.setGrantedRole(request.getRequestedRole()); // the ONLY place a requested role becomes a granted role
        applicant.setAccountStatus(AccountStatus.ACTIVE);

        auditService.record(adminId, AuditAction.REGISTRATION_APPROVED, "REGISTRATION_REQUEST", request.getId(),
                "applicantId=" + applicant.getId() + ";grantedRole=" + request.getRequestedRole());
        return RegistrationRequestResponse.from(request, profile);
    }

    @Transactional
    public RegistrationRequestResponse reject(Long requestId, Long adminId, String reason) {
        Users admin = requireActiveAdmin(adminId);
        RegistrationRequest request = requestRepo.findByIdForUpdate(requestId)
                .orElseThrow(() -> ApiException.notFound("REQUEST_NOT_FOUND", "Registration request not found"));
        Users applicant = guardDecision(request, admin);

        request.setStatus(RequestStatus.REJECTED);
        request.setReviewedAt(Instant.now());
        request.setReviewedBy(admin);
        request.setRejectionReason(InputNormalizer.blankToNull(reason));

        // Nothing is granted: the account keeps the CUSTOMER baseline but can no longer log in (REJECTED).
        applicant.setAccountStatus(AccountStatus.REJECTED);

        auditService.record(adminId, AuditAction.REGISTRATION_REJECTED, "REGISTRATION_REQUEST", request.getId(),
                "applicantId=" + applicant.getId() + ";reasonProvided=" + (request.getRejectionReason() != null));
        return RegistrationRequestResponse.from(request,
                operatorProfileRepo.findByUserId(applicant.getId()).orElse(null));
    }

    // ------------------------------------------------------------------ helpers

    private Users requireActiveAdmin(Long adminId) {
        Users admin = userRepo.findById(adminId)
                .orElseThrow(() -> ApiException.unauthorized("UNAUTHENTICATED", "Authentication is required"));
        if (admin.getGrantedRole() != Role.ADMIN || admin.getAccountStatus() != AccountStatus.ACTIVE) {
            throw ApiException.forbidden("FORBIDDEN", "Only active administrators can decide registration requests");
        }
        return admin;
    }

    /** Shared pre-conditions for approve/reject. Returns the applicant. */
    private Users guardDecision(RegistrationRequest request, Users admin) {
        Users applicant = request.getUser();
        if (applicant.getId().equals(admin.getId())) {
            throw ApiException.forbidden("SELF_APPROVAL_FORBIDDEN", "You cannot decide your own registration request");
        }
        if (request.getStatus() != RequestStatus.PENDING_APPROVAL) {
            throw ApiException.conflict("REQUEST_ALREADY_DECIDED",
                    "This request has already been " + request.getStatus().name().toLowerCase());
        }
        if (applicant.getAccountStatus() != AccountStatus.PENDING_APPROVAL) {
            throw ApiException.conflict("APPLICANT_STATE_INVALID",
                    "The applicant account is not awaiting approval");
        }
        return applicant;
    }

    private static String newReference() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String reference) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(reference.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
