package com.personal.smartpark.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.personal.smartpark.model.Vehicle;

@Repository
public interface VehicleRepo extends JpaRepository<Vehicle, Long> {

    Optional<Vehicle> findByPlateNumber(String plateNumber);

    boolean existsByPlateNumber(String plateNumber);

    List<Vehicle> findByOwnerIdOrderByCreatedAtDesc(Long ownerId);

    Optional<Vehicle> findByIdAndOwnerId(Long id, Long ownerId);

    @EntityGraph(attributePaths = {"owner"})
    Page<Vehicle> findAllBy(Pageable pageable);

    /** Case-insensitive search on plate, model and owner name. The term is bound as a parameter (no SQL injection). */
    @EntityGraph(attributePaths = {"owner"})
    @Query("""
            select v from Vehicle v
            where lower(v.plateNumber) like :term or lower(v.model) like :term or lower(v.ownerName) like :term""")
    Page<Vehicle> search(@Param("term") String likeTerm, Pageable pageable);

    /**
     * Gate picker: vehicles registered by a customer that are not parked right now.
     * {@code term} is a lower-cased contains-pattern ("%" matches everything); it is bound, never concatenated.
     */
    @EntityGraph(attributePaths = {"owner"})
    @Query(value = """
            select v from Vehicle v
            where v.owner is not null
              and not exists (select 1 from ParkingSession s
                              where s.vehicle = v and s.status = com.personal.smartpark.model.SessionStatus.ACTIVE)
              and (lower(v.plateNumber) like :term or lower(v.ownerName) like :term
                   or v.ownerPhone like :term or lower(v.model) like :term)""",
            countQuery = """
            select count(v) from Vehicle v
            where v.owner is not null
              and not exists (select 1 from ParkingSession s
                              where s.vehicle = v and s.status = com.personal.smartpark.model.SessionStatus.ACTIVE)
              and (lower(v.plateNumber) like :term or lower(v.ownerName) like :term
                   or v.ownerPhone like :term or lower(v.model) like :term)""")
    Page<Vehicle> findSelectable(@Param("term") String likeTerm, Pageable pageable);
}
