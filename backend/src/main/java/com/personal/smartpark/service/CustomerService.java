package com.personal.smartpark.service;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.personal.smartpark.DTO.CreateVehicleRequest;
import com.personal.smartpark.DTO.PageResponse;
import com.personal.smartpark.DTO.SessionResponse;
import com.personal.smartpark.DTO.UpdateProfileRequest;
import com.personal.smartpark.DTO.UserResponse;
import com.personal.smartpark.DTO.VehicleResponse;
import com.personal.smartpark.exception.ApiException;
import com.personal.smartpark.model.AuditAction;
import com.personal.smartpark.model.SessionStatus;
import com.personal.smartpark.model.Users;
import com.personal.smartpark.model.Vehicle;
import com.personal.smartpark.repo.ParkingQueueRepo;
import com.personal.smartpark.repo.ParkingSessionRepo;
import com.personal.smartpark.repo.UserRepo;
import com.personal.smartpark.repo.VehicleRepo;

/**
 * Customer self-service. Every method takes the caller's id from the verified principal (never from the URL or
 * body) and every query is scoped to it, so one customer can never read or change another customer's data (IDOR).
 */
@Service
public class CustomerService {

    private final UserRepo userRepo;
    private final VehicleRepo vehicleRepo;
    private final ParkingSessionRepo sessionRepo;
    private final ParkingQueueRepo queueRepo;
    private final ParkingService parkingService;
    private final AuditService auditService;

    public CustomerService(UserRepo userRepo, VehicleRepo vehicleRepo, ParkingSessionRepo sessionRepo,
            ParkingQueueRepo queueRepo, ParkingService parkingService, AuditService auditService) {
        this.userRepo = userRepo;
        this.vehicleRepo = vehicleRepo;
        this.sessionRepo = sessionRepo;
        this.queueRepo = queueRepo;
        this.parkingService = parkingService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public UserResponse profile(Long userId) {
        return UserResponse.from(user(userId));
    }

    /** Name only: the phone number is permanent. Also refreshes the owner name shown on the customer's vehicles. */
    @Transactional
    public UserResponse updateProfile(Long userId, UpdateProfileRequest req) {
        Users u = user(userId);
        u.setName(InputNormalizer.text(req.name()));
        for (Vehicle v : vehicleRepo.findByOwnerIdOrderByCreatedAtDesc(userId)) {
            v.setOwnerName(u.getName());
        }
        auditService.record(userId, AuditAction.PROFILE_UPDATED, "USER", userId, null);
        return UserResponse.from(u);
    }

    @Transactional(readOnly = true)
    public List<VehicleResponse> vehicles(Long userId) {
        List<Vehicle> vehicles = vehicleRepo.findByOwnerIdOrderByCreatedAtDesc(userId);
        Set<Long> parked = parkingService.parkedVehicleIds(vehicles.stream().map(Vehicle::getId).toList());
        Map<Long, Integer> positions = parkingService.queuePositions();
        return vehicles.stream()
                .map(v -> VehicleResponse.from(v, parked.contains(v.getId()), positions.get(v.getId()))).toList();
    }

    /**
     * Registers a plate to this customer for good: plate, type, owner and phone can never change afterwards
     * (also enforced by a database trigger). A plate that already exists is never re-assigned, otherwise anyone
     * could claim a stranger's car and read its parking history.
     */
    @Transactional
    public VehicleResponse addVehicle(Long userId, CreateVehicleRequest req) {
        Users u = user(userId);
        String plate = InputNormalizer.plate(req.plateNumber());
        if (vehicleRepo.existsByPlateNumber(plate)) {
            throw ApiException.conflict("PLATE_ALREADY_REGISTERED",
                    "This plate is already registered. Contact the parking office if it is yours.");
        }
        Vehicle v = new Vehicle();
        v.setPlateNumber(plate);
        v.setModel(InputNormalizer.text(req.model()));
        v.setVehicleType(req.vehicleType());
        v.setOwner(u);
        v.setOwnerName(u.getName());
        v.setOwnerPhone(u.getPhone());
        vehicleRepo.saveAndFlush(v);
        auditService.record(userId, AuditAction.VEHICLE_REGISTERED, "VEHICLE", v.getId(), null);
        return VehicleResponse.from(v, false, null);
    }

    /**
     * Only a vehicle that has never been used (a typo, say) can be removed. Once a vehicle has entered or waited,
     * it stays bound to this customer permanently. Someone else's vehicle id gives the same 404.
     */
    @Transactional
    public void removeVehicle(Long userId, Long vehicleId) {
        Vehicle v = vehicleRepo.findByIdAndOwnerId(vehicleId, userId)
                .orElseThrow(() -> ApiException.notFound("VEHICLE_NOT_FOUND", "Vehicle not found"));
        if (sessionRepo.existsByVehicleIdAndStatus(vehicleId, SessionStatus.ACTIVE)) {
            throw ApiException.conflict("VEHICLE_PARKED", "This vehicle is parked right now");
        }
        if (sessionRepo.existsByVehicleId(vehicleId) || queueRepo.existsByVehicleId(vehicleId)) {
            throw ApiException.conflict("VEHICLE_HAS_HISTORY",
                    "This vehicle has been used at the facility and stays linked to your account permanently");
        }
        vehicleRepo.delete(v);
        auditService.record(userId, AuditAction.VEHICLE_DELETED, "VEHICLE", vehicleId, "unusedRegistration=true");
    }

    @Transactional(readOnly = true)
    public PageResponse<SessionResponse> sessions(Long userId, int page, int size) {
        Pageable p = AdminService.pageable(page, size, Sort.by(Sort.Direction.DESC, "entryTime"));
        return PageResponse.of(parkingService.withPayments(sessionRepo.findByOwner(userId, p)));
    }

    private Users user(Long id) {
        return userRepo.findById(id)
                .orElseThrow(() -> ApiException.unauthorized("UNAUTHENTICATED", "Authentication is required"));
    }
}
