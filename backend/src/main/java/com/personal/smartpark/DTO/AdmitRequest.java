package com.personal.smartpark.DTO;

import jakarta.validation.constraints.Positive;

/** Optional body when admitting a waiting vehicle: a specific slot, or none for automatic allocation. */
public record AdmitRequest(@Positive Long slotId) {
}
