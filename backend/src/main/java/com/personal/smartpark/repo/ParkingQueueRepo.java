package com.personal.smartpark.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.personal.smartpark.model.ParkingQueueEntry;
import com.personal.smartpark.model.QueueStatus;

import jakarta.persistence.LockModeType;

@Repository
public interface ParkingQueueRepo extends JpaRepository<ParkingQueueEntry, Long> {

    /** The whole waiting list in priority order (per type: oldest first). Small by nature: one row per waiting car. */
    @Query("""
            select q from ParkingQueueEntry q join fetch q.vehicle
            where q.status = com.personal.smartpark.model.QueueStatus.WAITING
            order by q.requestedAt asc, q.id asc""")
    List<ParkingQueueEntry> findAllWaiting();

    Optional<ParkingQueueEntry> findByVehicleIdAndStatus(Long vehicleId, QueueStatus status);

    boolean existsByVehicleId(Long vehicleId);

    long countByStatus(QueueStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from ParkingQueueEntry q join fetch q.vehicle where q.id = :id")
    Optional<ParkingQueueEntry> findByIdForUpdate(@Param("id") Long id);
}
