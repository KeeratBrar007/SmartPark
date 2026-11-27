package com.personal.smartpark.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.personal.smartpark.DTO.StaffRequest;
import com.personal.smartpark.DTO.StaffResponse;
import com.personal.smartpark.exception.ApiException;
import com.personal.smartpark.model.AuditAction;
import com.personal.smartpark.model.StaffMember;
import com.personal.smartpark.repo.ParkingSlotRepo;
import com.personal.smartpark.repo.StaffMemberRepo;

/** Facility staff roster (admin only). */
@Service
public class StaffService {

    private final StaffMemberRepo staffRepo;
    private final ParkingSlotRepo slotRepo;
    private final AuditService auditService;

    public StaffService(StaffMemberRepo staffRepo, ParkingSlotRepo slotRepo, AuditService auditService) {
        this.staffRepo = staffRepo;
        this.slotRepo = slotRepo;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<StaffResponse> list() {
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : slotRepo.countSlotsPerStaff()) {
            counts.put((Long) row[0], (Long) row[1]);
        }
        return staffRepo.findAllByOrderByNameAsc().stream()
                .map(s -> StaffResponse.from(s, counts.getOrDefault(s.getId(), 0L))).toList();
    }

    @Transactional
    public StaffResponse create(Long adminId, StaffRequest req) {
        StaffMember s = new StaffMember();
        apply(s, req);
        staffRepo.saveAndFlush(s);
        auditService.record(adminId, AuditAction.STAFF_CREATED, "STAFF", s.getId(), "position=" + s.getPosition());
        return StaffResponse.from(s, 0);
    }

    @Transactional
    public StaffResponse update(Long adminId, Long id, StaffRequest req) {
        StaffMember s = find(id);
        apply(s, req);
        auditService.record(adminId, AuditAction.STAFF_UPDATED, "STAFF", id,
                "position=" + s.getPosition() + ";active=" + s.isActive());
        return StaffResponse.from(s, slotRepo.countByStaffId(id));
    }

    /** Slots assigned to this person are unassigned first (no cascade deletes anywhere). */
    @Transactional
    public void delete(Long adminId, Long id) {
        StaffMember s = find(id);
        int unassigned = slotRepo.unassignStaff(id);
        staffRepo.delete(s);
        auditService.record(adminId, AuditAction.STAFF_DELETED, "STAFF", id, "slotsUnassigned=" + unassigned);
    }

    StaffMember find(Long id) {
        return staffRepo.findById(id)
                .orElseThrow(() -> ApiException.notFound("STAFF_NOT_FOUND", "Staff member not found"));
    }

    private static void apply(StaffMember s, StaffRequest req) {
        s.setName(InputNormalizer.text(req.name()));
        s.setPosition(req.position());
        s.setPhone(InputNormalizer.blankToNull(req.phone()));
        s.setActive(req.active() == null || req.active());
    }
}
