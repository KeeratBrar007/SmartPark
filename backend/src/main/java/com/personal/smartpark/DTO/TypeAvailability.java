package com.personal.smartpark.DTO;

import java.math.BigDecimal;

import com.personal.smartpark.model.VehicleType;

public record TypeAvailability(VehicleType vehicleType, long total, long available, BigDecimal hourlyRate) {
}
