package com.personal.smartpark.service;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.personal.smartpark.DTO.PageResponse;
import com.personal.smartpark.DTO.RegistrationRequestResponse;
import com.personal.smartpark.DTO.UserResponse;
import com.personal.smartpark.DTO.UserStatusUpdateRequest;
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

/** Read models and account-status management for the admin dashboard. */
@Service
public class AdminService {

    private static final int MAX_PAGE_SIZE = 100;

    private final UserRepo userRepo;
    private final OperatorProfileRepo operatorProfileRepo;
    private final RegistrationRequestRepo requestRepo;
    private final AuditService auditService;

    public AdminService(UserRepo userRepo, OperatorProfileRepo operatorProfileRepo,
            RegistrationRequestRepo requestRepo, AuditService auditService) {
        this.userRepo = userRepo;
        this.operatorProfileRepo = operatorProfileRepo;
        this.requestRepo = requestRepo;
        this.auditService = auditService;
    }

    /** Page size is clamped to 1..100 so a client cannot ask for the whole table at once. */
    static Pageable pageable(int page, int size, Sort sort) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE), sort);
    }

    // ------------------------------------------------------------------ users

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> listUsers(Role role, AccountStatus status, int page, int size) {
        Pageable p = pageable(page, size, Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id")));
        Page<Users> result;
        if (role != null && status != null) {
            result = userRepo.findByGrantedRoleAndAccountStatus(role, status, p);
        } else if (role != null) {
            result = userRepo.findByGrantedRole(role, p);
        } else if (status != null) {
            result = userRepo.findByAccountStatus(status, p);
        } else {
            result = userRepo.findAllBy(p);
        }
        return PageResponse.of(result.map(UserResponse::from));
    }

    // ------------------------------------------------------------------ registration requests

    @Transactional(readOnly = true)
    public PageResponse<RegistrationRequestResponse> listRequests(RequestStatus status, int page, int size) {
        Pageable p = pageable(page, size, Sort.by(Sort.Direction.DESC, "submittedAt"));
        Page<RegistrationRequest> result = status == null ? requestRepo.findAllBy(p) : requestRepo.findByStatus(status, p);
        Set<Long> userIds = result.getContent().stream().map(r -> r.getUser().getId()).collect(Collectors.toSet());
        Map<Long, OperatorProfile> profiles = new HashMap<>();
        if (!userIds.isEmpty()) {
            for (OperatorProfile op : operatorProfileRepo.findByUserIdIn(userIds)) {
                profiles.put(op.getUser().getId(), op);
            }
        }
        return PageResponse.of(result.map(r -> RegistrationRequestResponse.from(r, profiles.get(r.getUser().getId()))));
    }

    @Transactional(readOnly = true)
    public RegistrationRequestResponse getRequest(Long id) {
        RegistrationRequest r = requestRepo.findDetailedById(id)
                .orElseThrow(() -> ApiException.notFound("REQUEST_NOT_FOUND", "Registration request not found"));
        return RegistrationRequestResponse.from(r, operatorProfileRepo.findByUserId(r.getUser().getId()).orElse(null));
    }

    // ------------------------------------------------------------------ status management

    @Transactional
    public UserResponse updateUserStatus(Long adminId, Long targetId, UserStatusUpdateRequest request) {
        if (adminId.equals(targetId)) {
            throw ApiException.forbidden("SELF_STATUS_CHANGE_FORBIDDEN", "You cannot change your own account status");
        }
        AccountStatus requested = request.status();
        if (requested != AccountStatus.ACTIVE && requested != AccountStatus.SUSPENDED) {
            throw ApiException.badRequest("INVALID_STATUS",
                    "Status can only be set to ACTIVE or SUSPENDED. Use approve/reject for registration requests.");
        }
        Users target = userRepo.findById(targetId)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
        if (target.getAccountStatus() == AccountStatus.PENDING_APPROVAL) {
            throw ApiException.conflict("USE_REGISTRATION_WORKFLOW",
                    "This account is awaiting approval. Approve or reject its registration request instead.");
        }
        AccountStatus before = target.getAccountStatus();
        if (before == requested) {
            return UserResponse.from(target);
        }
        target.setAccountStatus(requested);
        auditService.record(adminId, AuditAction.USER_STATUS_CHANGED, "USER", targetId,
                "from=" + before + ";to=" + requested);
        return UserResponse.from(target);
    }
}
