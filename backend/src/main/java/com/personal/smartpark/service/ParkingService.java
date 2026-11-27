package com.personal.smartpark.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.personal.smartpark.DTO.AvailabilityResponse;
import com.personal.smartpark.DTO.DashboardResponse;
import com.personal.smartpark.DTO.EntryResponse;
import com.personal.smartpark.DTO.FeeQuoteResponse;
import com.personal.smartpark.DTO.PageResponse;
import com.personal.smartpark.DTO.PaymentResponse;
import com.personal.smartpark.DTO.QueueEntryResponse;
import com.personal.smartpark.DTO.SessionResponse;
import com.personal.smartpark.DTO.TypeAvailability;
import com.personal.smartpark.DTO.VehicleEntryRequest;
import com.personal.smartpark.DTO.VehicleExitRequest;
import com.personal.smartpark.DTO.VehicleResponse;
import com.personal.smartpark.exception.ApiException;
import com.personal.smartpark.model.AuditAction;
import com.personal.smartpark.model.ParkingQueueEntry;
import com.personal.smartpark.model.ParkingSession;
import com.personal.smartpark.model.ParkingSlot;
import com.personal.smartpark.model.Payment;
import com.personal.smartpark.model.PaymentStatus;
import com.personal.smartpark.model.QueueStatus;
import com.personal.smartpark.model.SessionStatus;
import com.personal.smartpark.model.SlotStatus;
import com.personal.smartpark.model.Tariff;
import com.personal.smartpark.model.Vehicle;
import com.personal.smartpark.model.VehicleType;
import com.personal.smartpark.repo.ParkingQueueRepo;
import com.personal.smartpark.repo.ParkingSessionRepo;
import com.personal.smartpark.repo.ParkingSlotRepo;
import com.personal.smartpark.repo.PaymentRepo;
import com.personal.smartpark.repo.TariffRepo;
import com.personal.smartpark.repo.VehicleRepo;

/**
 * Gate operations. Each of entry and exit is ONE transaction (the old Node code ran 4-6 separate queries
 * with no transaction, so a failure half-way left slots occupied with no ticket, or tickets with no payment).
 */
@Service
public class ParkingService {

    private final VehicleRepo vehicleRepo;
    private final ParkingSlotRepo slotRepo;
    private final ParkingSessionRepo sessionRepo;
    private final PaymentRepo paymentRepo;
    private final TariffRepo tariffRepo;
    private final ParkingQueueRepo queueRepo;
    private final TariffService tariffService;
    private final AuditService auditService;

    /** Time zone used to decide where "today" starts for the dashboard revenue figure. */
    @Value("${app.business-zone:Asia/Kolkata}")
    private String businessZone;

    public ParkingService(VehicleRepo vehicleRepo, ParkingSlotRepo slotRepo, ParkingSessionRepo sessionRepo,
            PaymentRepo paymentRepo, TariffRepo tariffRepo, ParkingQueueRepo queueRepo, TariffService tariffService,
            AuditService auditService) {
        this.vehicleRepo = vehicleRepo;
        this.slotRepo = slotRepo;
        this.sessionRepo = sessionRepo;
        this.paymentRepo = paymentRepo;
        this.tariffRepo = tariffRepo;
        this.queueRepo = queueRepo;
        this.tariffService = tariffService;
        this.auditService = auditService;
    }

    // ------------------------------------------------------------------ entry + waiting list

    /**
     * Gate entry for a vehicle a customer has registered. Decided under a per-vehicle-type lock so two gates
     * cannot both hand out the last slot or jump the waiting list:
     * <ol>
     *   <li>someone of this type is already waiting and this vehicle is not first in line -> it joins (or stays
     *       on) the waiting list: waiting vehicles have priority;</li>
     *   <li>otherwise a free slot of its type is allocated and a ticket issued;</li>
     *   <li>no free slot -> it joins the waiting list.</li>
     * </ol>
     */
    @Transactional
    public EntryResponse enter(Long operatorId, VehicleEntryRequest req) {
        Vehicle vehicle = vehicleRepo.findById(req.vehicleId())
                .orElseThrow(() -> ApiException.notFound("VEHICLE_NOT_FOUND", "Vehicle not found"));
        if (vehicle.getOwner() == null) {
            throw ApiException.conflict("VEHICLE_NOT_REGISTERED",
                    "Only vehicles registered by a customer can enter. Ask the driver to add it in the SmartPark app.");
        }
        VehicleType type = vehicle.getVehicleType();
        tariffRepo.lockType(type).orElseThrow(() -> ApiException.conflict("TARIFF_MISSING",
                "No hourly rate is configured for " + type + " vehicles"));

        if (sessionRepo.existsByVehicleIdAndStatus(vehicle.getId(), SessionStatus.ACTIVE)) {
            throw ApiException.conflict("VEHICLE_ALREADY_PARKED", "This vehicle is already parked inside");
        }

        ParkingQueueEntry mine = queueRepo.findByVehicleIdAndStatus(vehicle.getId(), QueueStatus.WAITING).orElse(null);
        List<ParkingQueueEntry> line = waitingOfType(type);
        if (!line.isEmpty() && (mine == null || !line.get(0).getId().equals(mine.getId()))) {
            if (mine == null) {
                return EntryResponse.queued(enqueue(operatorId, vehicle, line.size() + 1),
                        "Other vehicles are already waiting for a " + type.name().toLowerCase() + " slot.");
            }
            int position = 1;
            while (position <= line.size() && !line.get(position - 1).getId().equals(mine.getId())) {
                position++;
            }
            ParkingQueueEntry first = line.get(0);
            throw ApiException.conflict("NOT_YOUR_TURN", vehicle.getPlateNumber() + " is #" + position
                    + " on the waiting list. " + first.getVehicle().getPlateNumber() + " (#1) must be admitted first.");
        }

        ParkingSlot slot;
        if (req.slotId() != null) {
            slot = slotRepo.findByIdForUpdate(req.slotId())
                    .orElseThrow(() -> ApiException.notFound("SLOT_NOT_FOUND", "Parking slot not found"));
            if (slot.getStatus() != SlotStatus.AVAILABLE) {
                throw ApiException.conflict("SLOT_UNAVAILABLE", "That slot is not available");
            }
            if (slot.getSlotType() != type) {
                throw ApiException.conflict("SLOT_TYPE_MISMATCH",
                        "Slot " + slot.getCode() + " is for " + slot.getSlotType() + " vehicles, not " + type);
            }
        } else {
            slot = slotRepo.lockFirstAvailable(type.name()).orElse(null);
            if (slot == null) {
                if (mine == null) {
                    return EntryResponse.queued(enqueue(operatorId, vehicle, 1),
                            "All " + type.name().toLowerCase() + " slots are taken.");
                }
                throw ApiException.conflict("NO_SLOT_AVAILABLE", "Still no free " + type.name().toLowerCase()
                        + " slot. " + vehicle.getPlateNumber() + " stays #1 on the waiting list.");
            }
        }

        slot.setStatus(SlotStatus.OCCUPIED);
        ParkingSession session = new ParkingSession();
        session.setTicketNumber("TKT-" + sessionRepo.nextTicketNumber());
        session.setVehicle(vehicle);
        session.setSlot(slot);
        session.setEntryTime(Instant.now());
        session.setStatus(SessionStatus.ACTIVE);
        session.setEnteredBy(operatorId);
        // The partial unique indexes (one ACTIVE session per vehicle / per slot) are the final guard against races.
        sessionRepo.saveAndFlush(session);

        if (mine != null) {
            mine.setStatus(QueueStatus.ADMITTED);
            mine.setResolvedAt(session.getEntryTime());
            mine.setResolvedBy(operatorId);
            mine.setSessionId(session.getId());
        }
        auditService.record(operatorId, AuditAction.VEHICLE_ENTRY, "PARKING_SESSION", session.getId(),
                "ticket=" + session.getTicketNumber() + ";slotId=" + slot.getId() + ";vehicleId=" + vehicle.getId()
                        + (mine != null ? ";fromQueueId=" + mine.getId() : ""));
        return EntryResponse.parked(SessionResponse.from(session, null));
    }

    private QueueEntryResponse enqueue(Long operatorId, Vehicle vehicle, int position) {
        ParkingQueueEntry q = new ParkingQueueEntry();
        q.setVehicle(vehicle);
        q.setVehicleType(vehicle.getVehicleType());
        q.setStatus(QueueStatus.WAITING);
        q.setRequestedAt(Instant.now());
        q.setRequestedBy(operatorId);
        queueRepo.saveAndFlush(q); // uq_queue_waiting_vehicle: a vehicle can only wait once
        auditService.record(operatorId, AuditAction.VEHICLE_QUEUED, "PARKING_QUEUE", q.getId(),
                "vehicleId=" + vehicle.getId() + ";type=" + vehicle.getVehicleType() + ";position=" + position);
        return QueueEntryResponse.from(q, position);
    }

    /** Admits a waiting vehicle. Only the first in line for its type can be admitted (see {@link #enter}). */
    @Transactional
    public EntryResponse admit(Long operatorId, Long queueId, Long slotId) {
        ParkingQueueEntry q = queueRepo.findByIdForUpdate(queueId)
                .orElseThrow(() -> ApiException.notFound("QUEUE_ENTRY_NOT_FOUND", "Waiting-list entry not found"));
        if (q.getStatus() != QueueStatus.WAITING) {
            throw ApiException.conflict("QUEUE_ENTRY_CLOSED", "This vehicle is no longer on the waiting list");
        }
        return enter(operatorId, new VehicleEntryRequest(q.getVehicle().getId(), slotId));
    }

    /** The vehicle gave up waiting (or was added by mistake). */
    @Transactional
    public void cancelQueueEntry(Long operatorId, Long queueId) {
        ParkingQueueEntry q = queueRepo.findByIdForUpdate(queueId)
                .orElseThrow(() -> ApiException.notFound("QUEUE_ENTRY_NOT_FOUND", "Waiting-list entry not found"));
        if (q.getStatus() != QueueStatus.WAITING) {
            throw ApiException.conflict("QUEUE_ENTRY_CLOSED", "This vehicle is no longer on the waiting list");
        }
        q.setStatus(QueueStatus.CANCELLED);
        q.setResolvedAt(Instant.now());
        q.setResolvedBy(operatorId);
        auditService.record(operatorId, AuditAction.QUEUE_CANCELLED, "PARKING_QUEUE", queueId,
                "vehicleId=" + q.getVehicle().getId());
    }

    /** Whole waiting list in priority order, with each vehicle's position within its type. */
    @Transactional(readOnly = true)
    public List<QueueEntryResponse> waitingList() {
        Map<VehicleType, Integer> counters = new EnumMap<>(VehicleType.class);
        List<QueueEntryResponse> out = new ArrayList<>();
        for (ParkingQueueEntry q : queueRepo.findAllWaiting()) {
            out.add(QueueEntryResponse.from(q, counters.merge(q.getVehicleType(), 1, Integer::sum)));
        }
        return out;
    }

    /** vehicleId -> 1-based position within its type, for vehicles currently waiting. */
    Map<Long, Integer> queuePositions() {
        Map<VehicleType, Integer> counters = new EnumMap<>(VehicleType.class);
        Map<Long, Integer> positions = new HashMap<>();
        for (ParkingQueueEntry q : queueRepo.findAllWaiting()) {
            positions.put(q.getVehicle().getId(), counters.merge(q.getVehicleType(), 1, Integer::sum));
        }
        return positions;
    }

    private List<ParkingQueueEntry> waitingOfType(VehicleType type) {
        return queueRepo.findAllWaiting().stream().filter(q -> q.getVehicleType() == type).toList();
    }

    /** Gate picker: registered vehicles that are not parked, searchable by plate, owner, phone or model. */
    @Transactional(readOnly = true)
    public PageResponse<VehicleResponse> selectableVehicles(String search, int page, int size) {
        Pageable p = AdminService.pageable(page, size, Sort.by(Sort.Direction.ASC, "plateNumber"));
        String term = InputNormalizer.likeTerm(search);
        Page<Vehicle> result = vehicleRepo.findSelectable(term == null ? "%" : term, p);
        Map<Long, Integer> positions = queuePositions();
        return PageResponse.of(result.map(v -> VehicleResponse.from(v, false, positions.get(v.getId()))));
    }

    // ------------------------------------------------------------------ exit

    @Transactional
    public SessionResponse exit(Long operatorId, VehicleExitRequest req) {
        String plate = InputNormalizer.plate(req.plateNumber());
        ParkingSession session = sessionRepo.findByPlateAndStatusForUpdate(plate, SessionStatus.ACTIVE)
                .orElseThrow(() -> ApiException.notFound("ACTIVE_SESSION_NOT_FOUND",
                        "No vehicle with this plate is currently parked"));

        Instant now = Instant.now();
        if (now.isBefore(session.getEntryTime())) {
            now = session.getEntryTime();
        }
        BigDecimal rate = tariffService.rateFor(session.getVehicle().getVehicleType());
        int hours = FeeCalculator.billedHours(session.getEntryTime(), now);
        BigDecimal amount = FeeCalculator.amount(hours, rate);

        session.setExitTime(now);
        session.setStatus(SessionStatus.COMPLETED);
        session.setExitedBy(operatorId);

        ParkingSlot slot = session.getSlot();
        if (slot.getStatus() == SlotStatus.OCCUPIED) {
            slot.setStatus(SlotStatus.AVAILABLE);
        }

        Payment payment = new Payment();
        payment.setSession(session);
        payment.setAmount(amount);
        payment.setBilledHours(hours);
        payment.setHourlyRate(rate);
        payment.setMethod(req.paymentMethod());
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setRecordedBy(operatorId);
        payment.setPaidAt(now);
        paymentRepo.saveAndFlush(payment);

        auditService.record(operatorId, AuditAction.VEHICLE_EXIT, "PARKING_SESSION", session.getId(),
                "ticket=" + session.getTicketNumber() + ";hours=" + hours + ";amount=" + amount + ";method="
                        + req.paymentMethod());
        return SessionResponse.from(session, PaymentResponse.from(payment, session));
    }

    @Transactional(readOnly = true)
    public FeeQuoteResponse quote(Long sessionId) {
        ParkingSession s = sessionRepo.findDetailedById(sessionId)
                .orElseThrow(() -> ApiException.notFound("SESSION_NOT_FOUND", "Parking session not found"));
        if (s.getStatus() != SessionStatus.ACTIVE) {
            throw ApiException.conflict("SESSION_NOT_ACTIVE", "This vehicle has already exited");
        }
        Instant now = Instant.now();
        BigDecimal rate = tariffService.rateFor(s.getVehicle().getVehicleType());
        int hours = FeeCalculator.billedHours(s.getEntryTime(), now.isBefore(s.getEntryTime()) ? s.getEntryTime() : now);
        return new FeeQuoteResponse(s.getId(), s.getTicketNumber(), s.getVehicle().getPlateNumber(),
                s.getVehicle().getVehicleType(), s.getEntryTime(), now, hours, rate, FeeCalculator.amount(hours, rate));
    }

    // ------------------------------------------------------------------ read models

    @Transactional(readOnly = true)
    public PageResponse<SessionResponse> sessions(SessionStatus status, String search, int page, int size) {
        Pageable p = AdminService.pageable(page, size, Sort.by(Sort.Direction.DESC, "entryTime"));
        String term = InputNormalizer.likeTerm(search);
        Page<ParkingSession> result;
        if (term != null) {
            result = status == null ? sessionRepo.search(term, p) : sessionRepo.searchByStatus(status, term, p);
        } else {
            result = status == null ? sessionRepo.findAllBy(p) : sessionRepo.findByStatus(status, p);
        }
        return PageResponse.of(withPayments(result));
    }

    /** Maps a page of sessions, attaching each one's payment with a single extra query. */
    Page<SessionResponse> withPayments(Page<ParkingSession> sessions) {
        Map<Long, Payment> payments = paymentsFor(sessions.getContent());
        return sessions.map(s -> {
            Payment pay = payments.get(s.getId());
            return SessionResponse.from(s, pay == null ? null : PaymentResponse.from(pay, s));
        });
    }

    List<SessionResponse> withPayments(List<ParkingSession> sessions) {
        Map<Long, Payment> payments = paymentsFor(sessions);
        List<SessionResponse> out = new ArrayList<>(sessions.size());
        for (ParkingSession s : sessions) {
            Payment pay = payments.get(s.getId());
            out.add(SessionResponse.from(s, pay == null ? null : PaymentResponse.from(pay, s)));
        }
        return out;
    }

    private Map<Long, Payment> paymentsFor(Collection<ParkingSession> sessions) {
        Set<Long> ids = sessions.stream().filter(s -> s.getStatus() == SessionStatus.COMPLETED)
                .map(ParkingSession::getId).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        return paymentRepo.findBySessionIdIn(ids).stream()
                .collect(Collectors.toMap(p -> p.getSession().getId(), Function.identity()));
    }

    @Transactional(readOnly = true)
    public PageResponse<VehicleResponse> vehicles(String search, int page, int size) {
        Pageable p = AdminService.pageable(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        String term = InputNormalizer.likeTerm(search);
        Page<Vehicle> result = term == null ? vehicleRepo.findAllBy(p) : vehicleRepo.search(term, p);
        Set<Long> parked = parkedVehicleIds(result.getContent().stream().map(Vehicle::getId).toList());
        Map<Long, Integer> positions = queuePositions();
        return PageResponse.of(result.map(v -> VehicleResponse.from(v, parked.contains(v.getId()), positions.get(v.getId()))));
    }

    Set<Long> parkedVehicleIds(Collection<Long> vehicleIds) {
        if (vehicleIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(sessionRepo.findVehicleIdsInStatus(vehicleIds, SessionStatus.ACTIVE));
    }

    @Transactional(readOnly = true)
    public PageResponse<PaymentResponse> payments(int page, int size) {
        Pageable p = AdminService.pageable(page, size, Sort.by(Sort.Direction.DESC, "paidAt"));
        return PageResponse.of(paymentRepo.findAllBy(p).map(PaymentResponse::from));
    }

    @Transactional(readOnly = true)
    public DashboardResponse dashboard() {
        long total = slotRepo.count();
        long available = slotRepo.countByStatus(SlotStatus.AVAILABLE);
        long occupied = slotRepo.countByStatus(SlotStatus.OCCUPIED);
        long outOfService = slotRepo.countByStatus(SlotStatus.OUT_OF_SERVICE);
        Instant startOfToday = LocalDate.now(ZoneId.of(businessZone)).atStartOfDay(ZoneId.of(businessZone)).toInstant();
        return new DashboardResponse(total, available, occupied, outOfService,
                sessionRepo.countByStatus(SessionStatus.ACTIVE), queueRepo.countByStatus(QueueStatus.WAITING),
                paymentRepo.revenueSince(startOfToday), paymentRepo.totalRevenue(), byType(),
                withPayments(sessionRepo.findTop5ByOrderByEntryTimeDesc()));
    }

    /** Public, aggregate-only (counts and rates). */
    @Transactional(readOnly = true)
    public AvailabilityResponse availability() {
        List<TypeAvailability> types = byType();
        long total = types.stream().mapToLong(TypeAvailability::total).sum();
        long free = types.stream().mapToLong(TypeAvailability::available).sum();
        return new AvailabilityResponse(total, free, types);
    }

    private List<TypeAvailability> byType() {
        Map<VehicleType, BigDecimal> rates = tariffRepo.findAll().stream()
                .collect(Collectors.toMap(Tariff::getVehicleType, Tariff::getHourlyRate));
        List<TypeAvailability> out = new ArrayList<>();
        for (VehicleType t : VehicleType.values()) {
            out.add(new TypeAvailability(t, slotRepo.countBySlotType(t),
                    slotRepo.countBySlotTypeAndStatus(t, SlotStatus.AVAILABLE), rates.get(t)));
        }
        return out;
    }

    // ------------------------------------------------------------------ admin

    @Transactional
    public void deleteVehicle(Long adminId, Long vehicleId) {
        Vehicle v = vehicleRepo.findById(vehicleId)
                .orElseThrow(() -> ApiException.notFound("VEHICLE_NOT_FOUND", "Vehicle not found"));
        if (sessionRepo.existsByVehicleId(vehicleId) || queueRepo.existsByVehicleId(vehicleId)) {
            throw ApiException.conflict("VEHICLE_HAS_HISTORY",
                    "This vehicle has parking history and cannot be deleted");
        }
        vehicleRepo.delete(v);
        auditService.record(adminId, AuditAction.VEHICLE_DELETED, "VEHICLE", vehicleId, "byAdmin=true");
    }
}
