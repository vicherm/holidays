package com.example.holidays.report;

import com.example.holidays.domain.HolidayWeekKey;
import com.example.holidays.domain.HolidayWeekRecord;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ReconciliationXlsxReportWriterTest {

    @Test
    void shouldPreserveForecastOrderKeepZeroRowsAndAppendHrcsOnlyEmployees() throws Exception {
        ReconciliationXlsxReportWriter writer = new ReconciliationXlsxReportWriter();

        List<String> forecastOrder = List.of("E2", "E1", "E3");
        List<HolidayWeekRecord> forecast = List.of(
                new HolidayWeekRecord(new HolidayWeekKey("E2", 2026, 30), BigDecimal.valueOf(2), "Forecast")
        );
        List<HolidayWeekRecord> hrcs = List.of(
                new HolidayWeekRecord(new HolidayWeekKey("E1", 2026, 30), BigDecimal.valueOf(1), "HRCS"),
                new HolidayWeekRecord(new HolidayWeekKey("E4", 2026, 30), BigDecimal.valueOf(5), "HRCS")
        );

        Path tempDir = Files.createTempDirectory("xlsx-report-test-");
        Path reportFile = tempDir.resolve("report.xlsx");
        writer.write(reportFile, forecastOrder, forecast, hrcs);

        try (XSSFWorkbook workbook = new XSSFWorkbook(Files.newInputStream(reportFile))) {
            var sheet = workbook.getSheet("reconciliation");

            assertThat(sheet.getRow(0).getCell(0).getStringCellValue()).isEqualTo("Employee");
            assertThat(sheet.getRow(0).getCell(1).getStringCellValue()).isEqualTo("2026-W30 Forecast");
            assertThat(sheet.getRow(0).getCell(2).getStringCellValue()).isEqualTo("2026-W30 HRCS");

            assertThat(sheet.getRow(1).getCell(0).getStringCellValue()).isEqualTo("E2");
            assertThat(sheet.getRow(2).getCell(0).getStringCellValue()).isEqualTo("E1");
            assertThat(sheet.getRow(3).getCell(0).getStringCellValue()).isEqualTo("E3");
            assertThat(sheet.getRow(4).getCell(0).getStringCellValue()).isEqualTo("E4");

            assertThat(sheet.getRow(1).getCell(1).getNumericCellValue()).isEqualTo(2d);
            assertThat(sheet.getRow(1).getCell(2).getNumericCellValue()).isEqualTo(0d);

            assertThat(sheet.getRow(2).getCell(1).getNumericCellValue()).isEqualTo(0d);
            assertThat(sheet.getRow(2).getCell(2).getNumericCellValue()).isEqualTo(1d);

            assertThat(sheet.getRow(3).getCell(1).getNumericCellValue()).isEqualTo(0d);
            assertThat(sheet.getRow(3).getCell(2).getNumericCellValue()).isEqualTo(0d);

            assertThat(sheet.getRow(4).getCell(1).getNumericCellValue()).isEqualTo(0d);
            assertThat(sheet.getRow(4).getCell(2).getNumericCellValue()).isEqualTo(5d);
        }
    }
}

