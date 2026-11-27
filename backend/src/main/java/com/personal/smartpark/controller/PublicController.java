package com.personal.smartpark.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.personal.smartpark.DTO.AvailabilityResponse;
import com.personal.smartpark.service.ParkingService;

/** Unauthenticated, rate-limited, aggregate-only endpoints (shown on the login page). */
@RestController
@RequestMapping("/api/public")
public class PublicController {

    private final ParkingService parkingService;

    public PublicController(ParkingService parkingService) {
        this.parkingService = parkingService;
    }

    @GetMapping("/availability")
    public AvailabilityResponse availability() {
        return parkingService.availability();
    }
}
