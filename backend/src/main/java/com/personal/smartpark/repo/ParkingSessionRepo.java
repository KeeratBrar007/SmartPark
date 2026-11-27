package com.personal.smartpark.repo;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.personal.smartpark.model.ParkingSession;
import com.personal.smartpark.model.SessionStatus;

import jakarta.persistence.LockModeType;

@Repository
public interface ParkingSessionRepo extends JpaRepository<ParkingSession, Long> {

    @Query(value = "SELECT nextval('ticket_number_seq')", nativeQuery = true)
    long nextTicketNumber();

    boolean existsByVehicleIdAndStatus(Long vehicleId, SessionStatus status);

    boolean existsByVehicleId(Long vehicleId);

    boolean existsBySlotId(Long slotId);

    long countByStatus(SessionStatus status);

    @Query("select s.vehicle.id from ParkingSession s where s.vehicle.id in :ids and s.status = :status")
    List<Long> findVehicleIdsInStatus(@Param("ids") Collection<Long> vehicleIds, @Param("status") SessionStatus status);

    /** Locks the live session of a plate so two exits for the same car cannot both bill it. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ParkingSession s join fetch s.vehicle v join fetch s.slot where v.plateNumber = :plate and s.status = :status")
    Optional<ParkingSession> findByPlateAndStatusForUpdate(@Param("plate") String plate,
            @Param("status") SessionStatus status);

    @EntityGraph(attributePaths = {"vehicle", "slot"})
    Optional<ParkingSession> findDetailedById(Long id);

    @EntityGraph(attributePaths = {"vehicle", "slot"})
    List<ParkingSession> findBySlotIdInAndStatus(Collection<Long> slotIds, SessionStatus status);

    @EntityGraph(attributePaths = {"vehicle", "slot"})
    Page<ParkingSession> findAllBy(Pageable pageable);

    @EntityGraph(attributePaths = {"vehicle", "slot"})
    Page<ParkingSession> findByStatus(SessionStatus status, Pageable pageable);

    /** Plate / ticket search. The term is bound as a parameter (no SQL injection). */
    @EntityGraph(attributePaths = {"vehicle", "slot"})
    @Query("""
            select s from ParkingSession s
            where lower(s.vehicle.plateNumber) like :term or lower(s.ticketNumber) like :term""")
    Page<ParkingSession> search(@Param("term") String likeTerm, Pageable pageable);

    @EntityGraph(attributePaths = {"vehicle", "slot"})
    @Query("""
            select s from ParkingSession s
            where s.status = :status
              and (lower(s.vehicle.plateNumber) like :term or lower(s.ticketNumber) like :term)""")
    Page<ParkingSession> searchByStatus(@Param("status") SessionStatus status, @Param("term") String likeTerm,
            Pageable pageable);

    /** Customer history: only sessions of vehicles the customer owns (IDOR-safe by construction). */
    @EntityGraph(attributePaths = {"vehicle", "slot"})
    @Query("select s from ParkingSession s where s.vehicle.owner.id = :ownerId")
    Page<ParkingSession> findByOwner(@Param("ownerId") Long ownerId, Pageable pageable);

    @EntityGraph(attributePaths = {"vehicle", "slot"})
    List<ParkingSession> findTop5ByOrderByEntryTimeDesc();
}
