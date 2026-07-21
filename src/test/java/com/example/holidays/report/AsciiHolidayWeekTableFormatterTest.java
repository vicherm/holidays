package com.example.holidays.report;

import com.example.holidays.domain.HolidayWeekKey;
import com.example.holidays.domain.HolidayWeekRecord;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AsciiHolidayWeekTableFormatterTest {

    private final AsciiHolidayWeekTableFormatter formatter = new AsciiHolidayWeekTableFormatter();

    @Test
    void shouldRenderOneRowPerEmployeeWithWeeksAsColumns() {
        List<HolidayWeekRecord> records = List.of(
                new HolidayWeekRecord(new HolidayWeekKey("E100", 2026, 28), new BigDecimal("2.0"), "HRCS"),
                new HolidayWeekRecord(new HolidayWeekKey("E100", 2026, 29), new BigDecimal("1.0"), "HRCS"),
                new HolidayWeekRecord(new HolidayWeekKey("E200", 2026, 29), new BigDecimal("3.5"), "HRCS")
        );

        String table = formatter.format("HRCS weekly holiday days", records);

        assertThat(table).contains("HRCS weekly holiday days");
        assertThat(table).contains("| Employee | 2026-W28 | 2026-W29 |");
        assertThat(table).contains("| E100     | 2        | 1        |");
        assertThat(table).contains("| E200     | 0        | 3.5      |");
    }

    @Test
    void shouldRenderNoDataMessageForEmptyRecords() {
        String table = formatter.format("Forecast weekly holiday days", List.of());

        assertThat(table).isEqualTo("Forecast weekly holiday days" + System.lineSeparator() + "(no data)");
    }
}

