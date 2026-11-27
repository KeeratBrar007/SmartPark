package com.personal.smartpark.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.personal.smartpark.DTO.AdminProvisionRequest;
import com.personal.smartpark.DTO.AuditLogResponse;
import com.personal.smartpark.DTO.CreateSlotRequest;
import com.personal.smartpark.DTO.PageResponse;
import com.personal.smartpark.DTO.RegistrationDecisionRequest;
import com.personal.smartpark.DTO.RegistrationRequestResponse;
import com.personal.smartpark.DTO.SlotResponse;
import com.personal.smartpark.DTO.SlotStatusUpdateRequest;
import com.personal.smartpark.DTO.StaffRequest;
import com.personal.smartpark.DTO.StaffResponse;
import com.personal.smartpark.DTO.TariffResponse;
import com.personal.smartpark.DTO.TariffUpdateRequest;
import com.personal.smartpark.DTO.UpdateSlotRequest;
import com.personal.smartpark.DTO.UserResponse;
import com.personal.smartpark.DTO.UserStatusUpdateRequest;
import com.personal.smartpark.DTO.UserSummary;
import com.personal.smartpark.model.AccountStatus;
import com.personal.smartpark.model.RequestStatus;
import com.personal.smartpark.model.Role;
import com.personal.smartpark.model.UserPrincipal;
import com.personal.smartpark.model.VehicleType;
import com.personal.smartpark.service.AdminProvisioningService;
import com.personal.smartpark.service.AdminService;
import com.personal.smartpark.service.AuditQueryService;
import com.personal.smartpark.service.ParkingService;
import com.personal.smartpark.service.RegistrationService;
import com.personal.smartpark.service.SlotService;
import com.personal.smartpark.service.StaffService;
import com.personal.smartpark.service.TariffService;

import jakarta.validation.Valid;

/** Everything under /api/admin/** requires an ACTIVE ADMIN (enforced in SecurityConfig and re-checked in services). */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;
    private final RegistrationService registrationService;
    private final AdminProvisioningService provisioningService;
    private final AuditQueryService auditQueryService;
    private final SlotService slotService;
    private final StaffService staffService;
    private final TariffService tariffService;
    private final ParkingService parkingService;

    public AdminController(AdminService adminService, RegistrationService registrationService,
            AdminProvisioningService provisioningService, AuditQueryService auditQueryService, SlotService slotService,
            StaffService staffService, TariffService tariffService, ParkingService parkingService) {
        this.adminService = adminService;
        this.registrationService = registrationService;
        this.provisioningService = provisioningService;
        this.auditQueryService = auditQueryService;
        this.slotService = slotService;
        this.staffService = staffService;
        this.tariffService = tariffService;
        this.parkingService = parkingService;
    }

    // ------------------------------------------------------------------ accounts

    @GetMapping("/users")
    public PageResponse<UserResponse> users(@RequestParam(required = false) Role role,
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return adminService.listUsers(role, status, page, size);
    }

    @PatchMapping("/users/{id}/status")
    public UserResponse updateStatus(@PathVariable Long id, @Valid @RequestBody UserStatusUpdateRequest body,
            @AuthenticationPrincipal UserPrincipal admin) {
        return adminService.updateUserStatus(admin.getId(), id, body);
    }

    /** Subsequent admins: created by an existing admin (the first one comes from the bootstrap flow). */
    @PostMapping("/users/admins")
    public ResponseEntity<UserSummary> createAdmin(@Valid @RequestBody AdminProvisionRequest body,
            @AuthenticationPrincipal UserPrincipal admin) {
        return ResponseEntity.status(HttpStatus.CREATED).body(provisioningService.createAdditionalAdmin(admin.getId(), body));
    }

    @GetMapping("/registration-requests")
    public PageResponse<RegistrationRequestResponse> registrationRequests(
            @RequestParam(required = false) RequestStatus status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return adminService.listRequests(status, page, size);
    }

    @GetMapping("/registration-requests/{id}")
    public RegistrationRequestResponse registrationRequest(@PathVariable Long id) {
        return adminService.getRequest(id);
    }

    @PatchMapping("/registration-requests/{id}/approve")
    public RegistrationRequestResponse approve(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal admin) {
        return registrationService.approve(id, admin.getId());
    }

    @PatchMapping("/registration-requests/{id}/reject")
    public RegistrationRequestResponse reject(@PathVariable Long id,
            @RequestBody(required = false) @Valid RegistrationDecisionRequest body,
            @AuthenticationPrincipal UserPrincipal admin) {
        return registrationService.reject(id, admin.getId(), body == null ? null : body.reason());
    }

    @GetMapping("/audit-logs")
    public PageResponse<AuditLogResponse> auditLogs(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return auditQueryService.list(page, size);
    }

    // ------------------------------------------------------------------ slots

    @PostMapping("/slots")
    public ResponseEntity<SlotResponse> createSlot(@Valid @RequestBody CreateSlotRequest body,
            @AuthenticationPrincipal UserPrincipal admin) {
        return ResponseEntity.status(HttpStatus.CREATED).body(slotService.create(admin.getId(), body));
    }

    @PutMapping("/slots/{id}")
    public SlotResponse updateSlot(@PathVariable Long id, @Valid @RequestBody UpdateSlotRequest body,
            @AuthenticationPrincipal UserPrincipal admin) {
        return slotService.update(admin.getId(), id, body);
    }

    @PatchMapping("/slots/{id}/status")
    public SlotResponse updateSlotStatus(@PathVariable Long id, @Valid @RequestBody SlotStatusUpdateRequest body,
            @AuthenticationPrincipal UserPrincipal admin) {
        return slotService.updateStatus(admin.getId(), id, body.status());
    }

    @DeleteMapping("/slots/{id}")
    public ResponseEntity<Void> deleteSlot(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal admin) {
        slotService.delete(admin.getId(), id);
        return ResponseEntity.noContent().build();
    }

    // ------------------------------------------------------------------ staff roster

    @GetMapping("/staff")
    public List<StaffResponse> staff() {
        return staffService.list();
    }

    @PostMapping("/staff")
    public ResponseEntity<StaffResponse> createStaff(@Valid @RequestBody StaffRequest body,
            @AuthenticationPrincipal UserPrincipal admin) {
        return ResponseEntity.status(HttpStatus.CREATED).body(staffService.create(admin.getId(), body));
    }

    @PutMapping("/staff/{id}")
    public StaffResponse updateStaff(@PathVariable Long id, @Valid @RequestBody StaffRequest body,
            @AuthenticationPrincipal UserPrincipal admin) {
        return staffService.update(admin.getId(), id, body);
    }

    @DeleteMapping("/staff/{id}")
    public ResponseEntity<Void> deleteStaff(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal admin) {
        staffService.delete(admin.getId(), id);
        return ResponseEntity.noContent().build();
    }

    // ------------------------------------------------------------------ tariffs + vehicles

    @PutMapping("/tariffs/{vehicleType}")
    public TariffResponse updateTariff(@PathVariable VehicleType vehicleType,
            @Valid @RequestBody TariffUpdateRequest body, @AuthenticationPrincipal UserPrincipal admin) {
        return tariffService.update(admin.getId(), vehicleType, body.hourlyRate());
    }

    @DeleteMapping("/vehicles/{id}")
    public ResponseEntity<Void> deleteVehicle(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal admin) {
        parkingService.deleteVehicle(admin.getId(), id);
        return ResponseEntity.noContent().build();
    }
}
