package com.personal.smartpark.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.personal.smartpark.DTO.CreateVehicleRequest;
import com.personal.smartpark.DTO.PageResponse;
import com.personal.smartpark.DTO.SessionResponse;
import com.personal.smartpark.DTO.UpdateProfileRequest;
import com.personal.smartpark.DTO.UserResponse;
import com.personal.smartpark.DTO.VehicleResponse;
import com.personal.smartpark.model.UserPrincipal;
import com.personal.smartpark.service.CustomerService;

import jakarta.validation.Valid;

/** "/me" only: the customer id always comes from the token, never from the URL (no IDOR surface). */
@RestController
@RequestMapping("/api/customers/me")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping
    public UserResponse profile(@AuthenticationPrincipal UserPrincipal me) {
        return customerService.profile(me.getId());
    }

    @PutMapping
    public UserResponse updateProfile(@Valid @RequestBody UpdateProfileRequest body,
            @AuthenticationPrincipal UserPrincipal me) {
        return customerService.updateProfile(me.getId(), body);
    }

    @GetMapping("/vehicles")
    public List<VehicleResponse> vehicles(@AuthenticationPrincipal UserPrincipal me) {
        return customerService.vehicles(me.getId());
    }

    @PostMapping("/vehicles")
    public ResponseEntity<VehicleResponse> addVehicle(@Valid @RequestBody CreateVehicleRequest body,
            @AuthenticationPrincipal UserPrincipal me) {
        return ResponseEntity.status(HttpStatus.CREATED).body(customerService.addVehicle(me.getId(), body));
    }

    @DeleteMapping("/vehicles/{id}")
    public ResponseEntity<Void> removeVehicle(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal me) {
        customerService.removeVehicle(me.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/sessions")
    public PageResponse<SessionResponse> sessions(@AuthenticationPrincipal UserPrincipal me,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return customerService.sessions(me.getId(), page, size);
    }
}
