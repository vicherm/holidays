package com.example.holidays.domain;

import java.math.BigDecimal;

public record HolidayWeekRecord(HolidayWeekKey key, BigDecimal daysTaken, String sourceName) {
}

