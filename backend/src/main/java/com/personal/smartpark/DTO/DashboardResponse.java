package com.personal.smartpark.DTO;

import java.math.BigDecimal;
import java.util.List;

public record DashboardResponse(
        long totalSlots,
        long available,
        long occupied,
        long outOfService,
        long activeSessions,
        long waiting,
        BigDecimal revenueToday,
        BigDecimal revenueTotal,
        List<TypeAvailability> byType,
        List<SessionResponse> recentSessions) {
}
