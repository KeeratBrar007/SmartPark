package com.personal.smartpark.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.personal.smartpark.model.ParkingSlot;
import com.personal.smartpark.model.SlotStatus;
import com.personal.smartpark.model.VehicleType;

import jakarta.persistence.LockModeType;

@Repository
public interface ParkingSlotRepo extends JpaRepository<ParkingSlot, Long> {

    boolean existsByCode(String code);

    @EntityGraph(attributePaths = {"staff"})
    List<ParkingSlot> findAllByOrderByCodeAsc();

    long countByStatus(SlotStatus status);

    long countBySlotTypeAndStatus(VehicleType type, SlotStatus status);

    long countBySlotType(VehicleType type);

    /** [staffId, slotCount] pairs for the roster screen (one query instead of one per staff member). */
    @Query("select s.staff.id, count(s) from ParkingSlot s where s.staff is not null group by s.staff.id")
    List<Object[]> countSlotsPerStaff();

    long countByStaffId(Long staffId);

    /**
     * Picks and row-locks the first free slot of a type. SKIP LOCKED means two gates processing entries at the
     * same moment each get a DIFFERENT slot instead of waiting for (or colliding on) the same one.
     */
    @Query(value = """
            SELECT * FROM parking_slots
            WHERE status = 'AVAILABLE' AND slot_type = :type
            ORDER BY zone, code
            LIMIT 1
            FOR UPDATE SKIP LOCKED""", nativeQuery = true)
    Optional<ParkingSlot> lockFirstAvailable(@Param("type") String type);

    /** SELECT ... FOR UPDATE on one slot (operator picked a specific slot, or admin changes its status). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ParkingSlot s where s.id = :id")
    Optional<ParkingSlot> findByIdForUpdate(@Param("id") Long id);

    @Modifying
    @Query("update ParkingSlot s set s.staff = null where s.staff.id = :staffId")
    int unassignStaff(@Param("staffId") Long staffId);
}
