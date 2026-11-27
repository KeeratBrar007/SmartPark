package com.personal.smartpark.service;

import java.nio.charset.StandardCharsets;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.personal.smartpark.DTO.AuthResponse;
import com.personal.smartpark.DTO.LoginRequest;
import com.personal.smartpark.DTO.RegisterRequest;
import com.personal.smartpark.DTO.RegisterResponse;
import com.personal.smartpark.DTO.UserSummary;
import com.personal.smartpark.exception.ApiException;
import com.personal.smartpark.model.AccountStatus;
import com.personal.smartpark.model.AuditAction;
import com.personal.smartpark.model.Role;
import com.personal.smartpark.model.Users;
import com.personal.smartpark.repo.UserRepo;
import com.personal.smartpark.validation.StrongPasswordValidator;

@Service
public class UserService {

    private final UserRepo userRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RegistrationService registrationService;
    private final AuditService auditService;
    /** Hash checked when the email is unknown so response time does not reveal which emails exist. */
    private final String dummyHash;

    public UserService(UserRepo userRepo, PasswordEncoder passwordEncoder, JwtService jwtService,
            RegistrationService registrationService, AuditService auditService) {
        this.userRepo = userRepo;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.registrationService = registrationService;
        this.auditService = auditService;
        this.dummyHash = passwordEncoder.encode("not-a-real-password-for-timing-only-1");
    }

    /**
     * Public registration. The role in the payload is only a request:
     * CUSTOMER -> active immediately; OPERATOR -> pending admin approval; ADMIN (or anything else) -> rejected.
     */
    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        String requested = request.role() == null ? "" : request.role().trim().toUpperCase();
        return switch (requested) {
            case "CUSTOMER" -> registerCustomer(request);
            case "OPERATOR" -> registrationService.submitOperatorApplication(request);
            case "ADMIN" -> throw ApiException.forbidden("ADMIN_REGISTRATION_FORBIDDEN",
                    "Administrator accounts cannot be created through public registration");
            default -> throw ApiException.badRequest("INVALID_ROLE", "Role must be CUSTOMER or OPERATOR");
        };
    }

    private RegisterResponse registerCustomer(RegisterRequest request) {
        String email = InputNormalizer.email(request.email());
        if (userRepo.existsByEmail(email)) {
            throw ApiException.conflict("EMAIL_ALREADY_REGISTERED", "This email is already registered");
        }
        Users user = new Users();
        user.setName(InputNormalizer.text(request.name()));
        user.setEmail(email);
        user.setPhone(InputNormalizer.text(request.phone()));
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setGrantedRole(Role.CUSTOMER);           // decided here, never by the client
        user.setAccountStatus(AccountStatus.ACTIVE);  // customers need no approval
        try {
            userRepo.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw ApiException.conflict("EMAIL_ALREADY_REGISTERED", "This email is already registered");
        }
        auditService.record(user.getId(), AuditAction.CUSTOMER_REGISTERED, "USER", user.getId(), null);
        return RegisterResponse.active(UserSummary.from(user), jwtService.generateToken(user));
    }

    /** Token is issued only after identity (password) AND account status are verified. */
    public AuthResponse login(LoginRequest request) {
        String email = InputNormalizer.email(request.email());
        String password = request.password();
        Users user = userRepo.findByEmail(email).orElse(null);

        boolean tooLongForBcrypt = password.getBytes(StandardCharsets.UTF_8).length > StrongPasswordValidator.MAX_BCRYPT_BYTES;
        if (user == null || tooLongForBcrypt) {
            if (!tooLongForBcrypt) {
                passwordEncoder.matches(password, dummyHash);
            }
            throw ApiException.unauthorized("INVALID_CREDENTIALS", "Invalid email or password");
        }
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw ApiException.unauthorized("INVALID_CREDENTIALS", "Invalid email or password");
        }
        switch (user.getAccountStatus()) {
            case ACTIVE -> {
                // allowed
            }
            case PENDING_APPROVAL -> throw ApiException.forbidden("ACCOUNT_PENDING_APPROVAL",
                    "Your registration is awaiting admin approval");
            case REJECTED -> throw ApiException.forbidden("ACCOUNT_REJECTED",
                    "Your registration request was not approved");
            case SUSPENDED -> throw ApiException.forbidden("ACCOUNT_SUSPENDED", "This account is suspended");
        }
        return AuthResponse.bearer(jwtService.generateToken(user), jwtService.getExpirationMs(),
                UserSummary.from(user));
    }

    public UserSummary me(Long userId) {
        return userRepo.findById(userId).map(UserSummary::from)
                .orElseThrow(() -> ApiException.unauthorized("UNAUTHENTICATED", "Authentication is required"));
    }
}
