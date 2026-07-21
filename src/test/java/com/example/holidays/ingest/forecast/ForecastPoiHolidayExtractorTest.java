package com.example.holidays.ingest.forecast;

import com.example.holidays.domain.HolidayWeekKey;
import com.example.holidays.domain.HolidayWeekRecord;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.lang.reflect.Field;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ForecastPoiHolidayExtractorTest {

    private static final WeekFields ISO = WeekFields.ISO;

    @Test
    void shouldReadWeeklySheetsFilterSupervisorAndConvertHoursToDays() throws Exception {
        Path tempDir = Files.createTempDirectory("forecast-extractor-test-");
        Path workbookPath = tempDir.resolve("Utilization Planning Tool FY26.xlsx");

        createWorkbook(workbookPath);

        ForecastPoiHolidayExtractor extractor = new ForecastPoiHolidayExtractor();
        List<HolidayWeekRecord> records = extractor.extract(workbookPath);

        Map<HolidayWeekKey, BigDecimal> byKey = records.stream()
                .collect(Collectors.toMap(HolidayWeekRecord::key, HolidayWeekRecord::daysTaken));

        LocalDate weekOneStart = LocalDate.of(2026, 7, 27);
        LocalDate weekTwoStart = LocalDate.of(2026, 8, 3);
        HolidayWeekKey johnWeekOne = new HolidayWeekKey("12345", weekOneStart.get(ISO.weekBasedYear()), weekOneStart.get(ISO.weekOfWeekBasedYear()));
        HolidayWeekKey johnWeekTwo = new HolidayWeekKey("12345", weekTwoStart.get(ISO.weekBasedYear()), weekTwoStart.get(ISO.weekOfWeekBasedYear()));
        HolidayWeekKey janeWeekTwo = new HolidayWeekKey("LPS00999999", weekTwoStart.get(ISO.weekBasedYear()), weekTwoStart.get(ISO.weekOfWeekBasedYear()));

        assertThat(byKey).containsEntry(johnWeekOne, BigDecimal.valueOf(2));
        assertThat(byKey).containsEntry(johnWeekTwo, BigDecimal.valueOf(1));
        assertThat(byKey).containsEntry(janeWeekTwo, BigDecimal.valueOf(2.5));
        assertThat(byKey.keySet().stream().map(HolidayWeekKey::employeeId)).doesNotContain("88888");
    }

    @Test
    void shouldOptionallySkipHiddenWeeklySheets() throws Exception {
        Path tempDir = Files.createTempDirectory("forecast-extractor-hidden-test-");
        Path workbookPath = tempDir.resolve("Utilization Planning Tool FY26.xlsx");

        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            workbook.createSheet("README");

            createWeekSheet(workbook, "P11-W1", LocalDate.of(2026, 7, 27), List.of(
                    new ForecastRow("Visible User 1001", "Vicher", 8)
            ));
            createWeekSheet(workbook, "P11-W2", LocalDate.of(2026, 8, 3), List.of(
                    new ForecastRow("Hidden User 1002", "Vicher", 8)
            ));

            int hiddenSheetIndex = workbook.getSheetIndex("P11-W2");
            workbook.setSheetHidden(hiddenSheetIndex, true);

            try (var outputStream = Files.newOutputStream(workbookPath)) {
                workbook.write(outputStream);
            }
        }

        ForecastPoiHolidayExtractor defaultExtractor = new ForecastPoiHolidayExtractor();
        List<HolidayWeekRecord> defaultRecords = defaultExtractor.extract(workbookPath);
        assertThat(defaultRecords).extracting(r -> r.key().employeeId()).contains("1001", "1002");

        ForecastPoiHolidayExtractor visibleOnlyExtractor = new ForecastPoiHolidayExtractor();
        setVisibleOnlyOption(visibleOnlyExtractor, true);
        List<HolidayWeekRecord> visibleOnlyRecords = visibleOnlyExtractor.extract(workbookPath);
        assertThat(visibleOnlyRecords).extracting(r -> r.key().employeeId()).contains("1001").doesNotContain("1002");
    }

    @Test
    void shouldUseConfiguredSupervisorName() throws Exception {
        Path tempDir = Files.createTempDirectory("forecast-extractor-supervisor-test-");
        Path workbookPath = tempDir.resolve("Utilization Planning Tool FY26.xlsx");

        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            workbook.createSheet("README");
            createWeekSheet(workbook, "P11-W1", LocalDate.of(2026, 7, 27), List.of(
                    new ForecastRow("Vicher User 1001", "Vicher", 8),
                    new ForecastRow("Marek User 1002", "Mical, Marek", 8)
            ));
            try (var outputStream = Files.newOutputStream(workbookPath)) {
                workbook.write(outputStream);
            }
        }

        ForecastPoiHolidayExtractor defaultExtractor = new ForecastPoiHolidayExtractor();
        List<HolidayWeekRecord> defaultRecords = defaultExtractor.extract(workbookPath);
        assertThat(defaultRecords).extracting(r -> r.key().employeeId()).contains("1001").doesNotContain("1002");

        ForecastPoiHolidayExtractor marekExtractor = new ForecastPoiHolidayExtractor();
        setSupervisorName(marekExtractor, "Marek");
        List<HolidayWeekRecord> marekRecords = marekExtractor.extract(workbookPath);
        assertThat(marekRecords).extracting(r -> r.key().employeeId()).contains("1002").doesNotContain("1001");
    }

    private void createWorkbook(Path workbookPath) throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            workbook.createSheet("README");
            createWeekSheet(workbook, "P11-W1", LocalDate.of(2026, 7, 27), List.of(
                    new ForecastRow("Doe, John 12345", "Vicher, Miroslav LPS00306072", 16),
                    new ForecastRow("Ignored, Other 88888", "Someone Else", 24)
            ));
            createWeekSheet(workbook, "P11-W2", LocalDate.of(2026, 8, 3), List.of(
                    new ForecastRow("Doe, John 12345", "Vicher, Miroslav LPS00306072", 8),
                    new ForecastRow("Smith, Jane LPS00999999", "Vicher", 20),
                    new ForecastRow("Zero, Hours 54321", "Vicher", 0)
            ));
            try (var outputStream = Files.newOutputStream(workbookPath)) {
                workbook.write(outputStream);
            }
        }
    }

    private void createWeekSheet(XSSFWorkbook workbook, String sheetName, LocalDate weekStartDate, List<ForecastRow> rows) {
        var sheet = workbook.createSheet(sheetName);

        Row row0 = sheet.createRow(0);
        row0.createCell(0).setCellValue("CGI Period - Current Period");
        row0.createCell(1).setCellValue(sheetName);

        Row row1 = sheet.createRow(1);
        row1.createCell(0).setCellValue("Week Start Date Current Period");
        row1.createCell(1).setCellValue(java.sql.Date.valueOf(weekStartDate));

        Row header = sheet.createRow(19);
        header.createCell(0).setCellValue("Member");
        header.createCell(1).setCellValue("Member's Supervisor");
        header.createCell(2).setCellValue("Non-Worked Hours");

        int rowIndex = 20;
        for (ForecastRow forecastRow : rows) {
            Row row = sheet.createRow(rowIndex++);
            row.createCell(0).setCellValue(forecastRow.member());
            row.createCell(1).setCellValue(forecastRow.supervisor());
            row.createCell(2).setCellValue(forecastRow.holidayHours());
        }
    }

    private void setVisibleOnlyOption(ForecastPoiHolidayExtractor extractor, boolean enabled) throws Exception {
        Field field = ForecastPoiHolidayExtractor.class.getDeclaredField("forecastOnlyVisibleSheets");
        field.setAccessible(true);
        field.setBoolean(extractor, enabled);
    }

    private void setSupervisorName(ForecastPoiHolidayExtractor extractor, String supervisorName) throws Exception {
        Field field = ForecastPoiHolidayExtractor.class.getDeclaredField("forecastSupervisorName");
        field.setAccessible(true);
        field.set(extractor, supervisorName);
    }

    private record ForecastRow(String member, String supervisor, double holidayHours) {
    }
}


