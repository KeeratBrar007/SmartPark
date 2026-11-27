package com.personal.smartpark.service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.personal.smartpark.DTO.CreateSlotRequest;
import com.personal.smartpark.DTO.SlotResponse;
import com.personal.smartpark.DTO.UpdateSlotRequest;
import com.personal.smartpark.exception.ApiException;
import com.personal.smartpark.model.AuditAction;
import com.personal.smartpark.model.ParkingSession;
import com.personal.smartpark.model.ParkingSlot;
import com.personal.smartpark.model.SessionStatus;
import com.personal.smartpark.model.SlotStatus;
import com.personal.smartpark.model.StaffMember;
import com.personal.smartpark.repo.ParkingSessionRepo;
import com.personal.smartpark.repo.ParkingSlotRepo;

/**
 * Slot inventory. Reading is open to operators; changes are admin-only (enforced in SecurityConfig).
 * OCCUPIED is never set here: only the entry/exit workflow in {@link ParkingService} changes occupancy.
 * (The old app let anyone flip Is_Occupied by clicking a slot, which desynchronised slots from tickets.)
 */
@Service
public class SlotService {

    private final ParkingSlotRepo slotRepo;
    private final ParkingSessionRepo sessionRepo;
    private final StaffService staffService;
    private final AuditService auditService;

    public SlotService(ParkingSlotRepo slotRepo, ParkingSessionRepo sessionRepo, StaffService staffService,
            AuditService auditService) {
        this.slotRepo = slotRepo;
        this.sessionRepo = sessionRepo;
        this.staffService = staffService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<SlotResponse> list() {
        List<ParkingSlot> slots = slotRepo.findAllByOrderByCodeAsc();
        List<Long> ids = slots.stream().map(ParkingSlot::getId).toList();
        Map<Long, ParkingSession> active = ids.isEmpty() ? Map.of()
                : sessionRepo.findBySlotIdInAndStatus(ids, SessionStatus.ACTIVE).stream()
                        .collect(Collectors.toMap(s -> s.getSlot().getId(), Function.identity()));
        return slots.stream().map(s -> SlotResponse.from(s, active.get(s.getId()))).toList();
    }

    @Transactional
    public SlotResponse create(Long adminId, CreateSlotRequest req) {
        String code = InputNormalizer.code(req.code());
        if (slotRepo.existsByCode(code)) {
            throw ApiException.conflict("SLOT_CODE_TAKEN", "A slot with this code already exists");
        }
        ParkingSlot slot = new ParkingSlot();
        slot.setCode(code);
        slot.setZone(InputNormalizer.text(req.zone()));
        slot.setSlotType(req.slotType());
        slot.setStatus(SlotStatus.AVAILABLE);
        slot.setStaff(req.staffId() == null ? null : staffService.find(req.staffId()));
        try {
            slotRepo.saveAndFlush(slot);
        } catch (DataIntegrityViolationException e) {
            throw ApiException.conflict("SLOT_CODE_TAKEN", "A slot with this code already exists");
        }
        auditService.record(adminId, AuditAction.SLOT_CREATED, "SLOT", slot.getId(),
                "code=" + code + ";type=" + slot.getSlotType());
        return SlotResponse.from(slot, null);
    }

    @Transactional
    public SlotResponse update(Long adminId, Long id, UpdateSlotRequest req) {
        ParkingSlot slot = lock(id);
        if (slot.getStatus() == SlotStatus.OCCUPIED && slot.getSlotType() != req.slotType()) {
            throw ApiException.conflict("SLOT_OCCUPIED", "The slot type cannot change while a vehicle is parked in it");
        }
        StaffMember staff = req.staffId() == null ? null : staffService.find(req.staffId());
        slot.setZone(InputNormalizer.text(req.zone()));
        slot.setSlotType(req.slotType());
        slot.setStaff(staff);
        auditService.record(adminId, AuditAction.SLOT_UPDATED, "SLOT", id,
                "type=" + slot.getSlotType() + ";staffId=" + (staff == null ? "none" : staff.getId()));
        return SlotResponse.from(slot, activeSession(slot));
    }

    /** Admin may only toggle AVAILABLE <-> OUT_OF_SERVICE, and never on a slot that currently holds a vehicle. */
    @Transactional
    public SlotResponse updateStatus(Long adminId, Long id, SlotStatus requested) {
        if (requested == SlotStatus.OCCUPIED) {
            throw ApiException.badRequest("INVALID_STATUS",
                    "OCCUPIED is set automatically by vehicle entry. Use AVAILABLE or OUT_OF_SERVICE.");
        }
        ParkingSlot slot = lock(id);
        if (slot.getStatus() == SlotStatus.OCCUPIED) {
            throw ApiException.conflict("SLOT_OCCUPIED", "A vehicle is parked in this slot. Process its exit first.");
        }
        SlotStatus before = slot.getStatus();
        if (before != requested) {
            slot.setStatus(requested);
            auditService.record(adminId, AuditAction.SLOT_STATUS_CHANGED, "SLOT", id, "from=" + before + ";to=" + requested);
        }
        return SlotResponse.from(slot, null);
    }

    /** A slot with any parking history is kept (history references it); mark it OUT_OF_SERVICE instead. */
    @Transactional
    public void delete(Long adminId, Long id) {
        ParkingSlot slot = lock(id);
        if (sessionRepo.existsBySlotId(id)) {
            throw ApiException.conflict("SLOT_HAS_HISTORY",
                    "This slot has parking history and cannot be deleted. Mark it out of service instead.");
        }
        slotRepo.delete(slot);
        auditService.record(adminId, AuditAction.SLOT_DELETED, "SLOT", id, "code=" + slot.getCode());
    }

    private ParkingSlot lock(Long id) {
        return slotRepo.findByIdForUpdate(id)
                .orElseThrow(() -> ApiException.notFound("SLOT_NOT_FOUND", "Parking slot not found"));
    }

    private ParkingSession activeSession(ParkingSlot slot) {
        if (slot.getStatus() != SlotStatus.OCCUPIED) {
            return null;
        }
        List<ParkingSession> s = sessionRepo.findBySlotIdInAndStatus(List.of(slot.getId()), SessionStatus.ACTIVE);
        return s.isEmpty() ? null : s.get(0);
    }
}
