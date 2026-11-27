package com.personal.smartpark.DTO;

import java.util.List;

/** Public, aggregate-only view: counts and rates. No plates, tickets or personal data. */
public record AvailabilityResponse(long totalSlots, long totalAvailable, List<TypeAvailability> byType) {
}
