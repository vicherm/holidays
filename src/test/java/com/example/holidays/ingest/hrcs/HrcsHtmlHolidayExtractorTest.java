package com.example.holidays.ingest.hrcs;

import com.example.holidays.domain.HolidayWeekKey;
import com.example.holidays.domain.HolidayWeekRecord;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HrcsHtmlHolidayExtractorTest {

    private static final WeekFields ISO = WeekFields.ISO;

    @Test
    void shouldCountOnlyWeekdayApprovedHolidaysAndAggregateByIsoWeek() throws Exception {
        Path tempDir = Files.createTempDirectory("hrcs-extractor-test-");
        Path htmlPath = tempDir.resolve("ps_2026_07.html");

        createHtmlFile(htmlPath);

        HrcsHtmlHolidayExtractor extractor = new HrcsHtmlHolidayExtractor();
        List<HolidayWeekRecord> records = extractor.extract(List.of(htmlPath));

        Map<HolidayWeekKey, BigDecimal> byKey = records.stream()
                .collect(Collectors.toMap(HolidayWeekRecord::key, HolidayWeekRecord::daysTaken));

        LocalDate week28Date = LocalDate.of(2026, 7, 7);
        LocalDate week29Date = LocalDate.of(2026, 7, 13);
        HolidayWeekKey week28Key = new HolidayWeekKey("E100", week28Date.get(ISO.weekBasedYear()), week28Date.get(ISO.weekOfWeekBasedYear()));
        HolidayWeekKey week29Key = new HolidayWeekKey("E100", week29Date.get(ISO.weekBasedYear()), week29Date.get(ISO.weekOfWeekBasedYear()));

        assertThat(byKey).containsEntry(week28Key, BigDecimal.valueOf(2));
        assertThat(byKey).containsEntry(week29Key, BigDecimal.valueOf(1));
        assertThat(byKey.keySet().stream().map(HolidayWeekKey::employeeId)).doesNotContain("E200");
    }

    private void createHtmlFile(Path htmlPath) throws Exception {
        String html = """
                <!DOCTYPE html>
                <html><body>
                <table border='1'>
                  <tr>
                    <th>Last Name</th><th>First Name</th><th>Employee ID</th><th>Total</th>
                    <th>Tue.<br />07</th><th>Fri.<br />10</th><th>Sat.<br />11</th><th>Mon.<br />13</th>
                  </tr>
                  <tr>
                    <td>Employee</td><td>John</td><td>E100</td><td>24.00</td>
                    <td>AAB\n08.00</td><td>AAB 08.00</td><td>AAB 08.00</td><td>AAB 08.00</td>
                  </tr>
                  <tr>
                    <td>Weekend</td><td>Jane</td><td>E200</td><td>08.00</td>
                    <td>-</td><td>-</td><td>AAB 08.00</td><td>-</td>
                  </tr>
                </table>
                </body></html>
                """;
        Files.writeString(htmlPath, html);
    }
}
