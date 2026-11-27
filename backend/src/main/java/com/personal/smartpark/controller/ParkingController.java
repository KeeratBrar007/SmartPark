package com.personal.smartpark.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.personal.smartpark.DTO.AdmitRequest;
import com.personal.smartpark.DTO.DashboardResponse;
import com.personal.smartpark.DTO.EntryResponse;
import com.personal.smartpark.DTO.FeeQuoteResponse;
import com.personal.smartpark.DTO.PageResponse;
import com.personal.smartpark.DTO.PaymentResponse;
import com.personal.smartpark.DTO.QueueEntryResponse;
import com.personal.smartpark.DTO.SessionResponse;
import com.personal.smartpark.DTO.SlotResponse;
import com.personal.smartpark.DTO.TariffResponse;
import com.personal.smartpark.DTO.VehicleEntryRequest;
import com.personal.smartpark.DTO.VehicleExitRequest;
import com.personal.smartpark.DTO.VehicleResponse;
import com.personal.smartpark.model.SessionStatus;
import com.personal.smartpark.model.UserPrincipal;
import com.personal.smartpark.service.ParkingService;
import com.personal.smartpark.service.SlotService;
import com.personal.smartpark.service.TariffService;

import jakarta.validation.Valid;

/** Gate operations and read models for OPERATOR and ADMIN (enforced in SecurityConfig). */
@RestController
@RequestMapping("/api/parking")
public class ParkingController {

    private final ParkingService parkingService;
    private final SlotService slotService;
    private final TariffService tariffService;

    public ParkingController(ParkingService parkingService, SlotService slotService, TariffService tariffService) {
        this.parkingService = parkingService;
        this.slotService = slotService;
        this.tariffService = tariffService;
    }

    @GetMapping("/dashboard")
    public DashboardResponse dashboard() {
        return parkingService.dashboard();
    }

    @GetMapping("/slots")
    public List<SlotResponse> slots() {
        return slotService.list();
    }

    @GetMapping("/tariffs")
    public List<TariffResponse> tariffs() {
        return tariffService.list();
    }

    /**
     * Gate entry for a customer-registered vehicle (chosen from {@code /vehicles/selectable}).
     * 201 = ticket issued (slot allocated). 202 = no slot / others waiting: the vehicle joined the waiting list.
     */
    @PostMapping("/entry")
    public ResponseEntity<EntryResponse> entry(@Valid @RequestBody VehicleEntryRequest body,
            @AuthenticationPrincipal UserPrincipal operator) {
        return respond(parkingService.enter(operator.getId(), body));
    }

    /** Registered vehicles that are not parked: the list the gate keeper picks from. */
    @GetMapping("/vehicles/selectable")
    public PageResponse<VehicleResponse> selectableVehicles(@RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return parkingService.selectableVehicles(search, page, size);
    }

    /** Waiting list in priority order (first come, first served per vehicle type). */
    @GetMapping("/queue")
    public List<QueueEntryResponse> queue() {
        return parkingService.waitingList();
    }

    /** Admit a waiting vehicle (must be #1 for its type, and a slot must be free). */
    @PostMapping("/queue/{id}/admit")
    public ResponseEntity<EntryResponse> admit(@PathVariable Long id,
            @Valid @RequestBody(required = false) AdmitRequest body, @AuthenticationPrincipal UserPrincipal operator) {
        return respond(parkingService.admit(operator.getId(), id, body == null ? null : body.slotId()));
    }

    /** Remove a vehicle from the waiting list (it left, or was added by mistake). */
    @DeleteMapping("/queue/{id}")
    public ResponseEntity<Void> cancelQueue(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal operator) {
        parkingService.cancelQueueEntry(operator.getId(), id);
        return ResponseEntity.noContent().build();
    }

    private static ResponseEntity<EntryResponse> respond(EntryResponse r) {
        return ResponseEntity.status(r.isParked() ? HttpStatus.CREATED : HttpStatus.ACCEPTED).body(r);
    }

    /** Closes the session, computes the fee from the tariff, records the payment and frees the slot. */
    @PostMapping("/exit")
    public SessionResponse exit(@Valid @RequestBody VehicleExitRequest body,
            @AuthenticationPrincipal UserPrincipal operator) {
        return parkingService.exit(operator.getId(), body);
    }

    @GetMapping("/sessions")
    public PageResponse<SessionResponse> sessions(@RequestParam(required = false) SessionStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return parkingService.sessions(status, search, page, size);
    }

    @GetMapping("/sessions/{id}/quote")
    public FeeQuoteResponse quote(@PathVariable Long id) {
        return parkingService.quote(id);
    }

    @GetMapping("/vehicles")
    public PageResponse<VehicleResponse> vehicles(@RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return parkingService.vehicles(search, page, size);
    }

    @GetMapping("/payments")
    public PageResponse<PaymentResponse> payments(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return parkingService.payments(page, size);
    }
}
