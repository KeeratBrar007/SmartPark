package com.personal.smartpark.repo;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.personal.smartpark.model.Tariff;
import com.personal.smartpark.model.VehicleType;

import jakarta.persistence.LockModeType;

@Repository
public interface TariffRepo extends JpaRepository<Tariff, VehicleType> {

    /**
     * Row lock on the tariff of one vehicle type. Used as a per-type mutex for gate entries, so the
     * "is anyone waiting? is a slot free?" decision is made by one gate at a time for that type.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Tariff t where t.vehicleType = :type")
    Optional<Tariff> lockType(@Param("type") VehicleType type);
}
