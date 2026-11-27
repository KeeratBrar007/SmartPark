package com.personal.smartpark.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.personal.smartpark.DTO.TariffResponse;
import com.personal.smartpark.exception.ApiException;
import com.personal.smartpark.model.AuditAction;
import com.personal.smartpark.model.Tariff;
import com.personal.smartpark.model.VehicleType;
import com.personal.smartpark.repo.TariffRepo;

@Service
public class TariffService {

    private final TariffRepo tariffRepo;
    private final AuditService auditService;

    public TariffService(TariffRepo tariffRepo, AuditService auditService) {
        this.tariffRepo = tariffRepo;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<TariffResponse> list() {
        return tariffRepo.findAll().stream()
                .sorted(Comparator.comparing(Tariff::getVehicleType))
                .map(TariffResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BigDecimal rateFor(VehicleType type) {
        return tariffRepo.findById(type).map(Tariff::getHourlyRate)
                .orElseThrow(() -> ApiException.conflict("TARIFF_MISSING",
                        "No hourly rate is configured for " + type + " vehicles"));
    }

    @Transactional
    public TariffResponse update(Long adminId, VehicleType type, BigDecimal hourlyRate) {
        Tariff tariff = tariffRepo.findById(type).orElseGet(() -> {
            Tariff t = new Tariff();
            t.setVehicleType(type);
            return t;
        });
        BigDecimal before = tariff.getHourlyRate();
        tariff.setHourlyRate(hourlyRate.setScale(2, java.math.RoundingMode.HALF_UP));
        tariff.setUpdatedAt(Instant.now());
        tariff.setUpdatedBy(adminId);
        tariffRepo.save(tariff);
        auditService.record(adminId, AuditAction.TARIFF_UPDATED, "TARIFF", null,
                "type=" + type + ";from=" + before + ";to=" + tariff.getHourlyRate());
        return TariffResponse.from(tariff);
    }
}
