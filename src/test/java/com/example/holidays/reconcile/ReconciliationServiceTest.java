package com.example.holidays.reconcile;

import com.example.holidays.domain.HolidayWeekKey;
import com.example.holidays.domain.HolidayWeekRecord;
import com.example.holidays.domain.ReconciliationStatus;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ReconciliationServiceTest {

    private final ReconciliationService service = new ReconciliationService();

    @Test
    void shouldClassifyAllStatuses() {
        HolidayWeekKey k1 = new HolidayWeekKey("E1", 2026, 30);
        HolidayWeekKey k2 = new HolidayWeekKey("E2", 2026, 30);
        HolidayWeekKey k3 = new HolidayWeekKey("E3", 2026, 30);
        HolidayWeekKey k4 = new HolidayWeekKey("E4", 2026, 30);

        List<HolidayWeekRecord> hrcs = List.of(
                new HolidayWeekRecord(k1, new BigDecimal("2.0"), "HRCS"),
                new HolidayWeekRecord(k2, new BigDecimal("1.0"), "HRCS"),
                new HolidayWeekRecord(k3, new BigDecimal("3.0"), "HRCS")
        );

        List<HolidayWeekRecord> forecast = List.of(
                new HolidayWeekRecord(k1, new BigDecimal("2.0"), "Forecast"),
                new HolidayWeekRecord(k2, new BigDecimal("1.5"), "Forecast"),
                new HolidayWeekRecord(k4, new BigDecimal("4.0"), "Forecast")
        );

        var results = service.reconcile(hrcs, forecast);

        assertThat(results).hasSize(4);
        assertThat(results)
                .extracting(r -> r.key().employeeId(), r -> r.status())
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("E1", ReconciliationStatus.MATCH),
                        org.assertj.core.groups.Tuple.tuple("E2", ReconciliationStatus.MISMATCH),
                        org.assertj.core.groups.Tuple.tuple("E3", ReconciliationStatus.MISSING_IN_FORECAST),
                        org.assertj.core.groups.Tuple.tuple("E4", ReconciliationStatus.MISSING_IN_HRCS)
                );
    }
}

