package com.personal.smartpark.DTO;

import com.personal.smartpark.model.SlotStatus;

import jakarta.validation.constraints.NotNull;

/** Only AVAILABLE or OUT_OF_SERVICE may be requested. OCCUPIED is set by the entry workflow alone. */
public record SlotStatusUpdateRequest(@NotNull(message = "Status is required") SlotStatus status) {
}
