package com.personal.smartpark.DTO;

import java.math.BigDecimal;
import java.time.Instant;

import com.personal.smartpark.model.Tariff;
import com.personal.smartpark.model.VehicleType;

public record TariffResponse(VehicleType vehicleType, BigDecimal hourlyRate, Instant updatedAt) {

    public static TariffResponse from(Tariff t) {
        return new TariffResponse(t.getVehicleType(), t.getHourlyRate(), t.getUpdatedAt());
    }
}
