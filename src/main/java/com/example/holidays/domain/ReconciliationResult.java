package com.example.holidays.domain;

import java.math.BigDecimal;

public record ReconciliationResult(
        HolidayWeekKey key,
        BigDecimal hrcsDays,
        BigDecimal forecastDays,
        ReconciliationStatus status
) {
}

