package com.example.holidays.report;

import com.example.holidays.domain.EmployeeInfo;
import com.example.holidays.domain.HolidayWeekKey;
import com.example.holidays.domain.HolidayWeekRecord;
import com.example.holidays.domain.IsoWeek;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ReconciliationXlsxReportWriterTest {

    @Test
    void shouldUseForecastWeeksKeepOrderAndHighlightDifferences() throws Exception {
        ReconciliationXlsxReportWriter writer = new ReconciliationXlsxReportWriter();

        List<EmployeeInfo> forecastEmployees = List.of(
                new EmployeeInfo("E2", "Beta Two"),
                new EmployeeInfo("E1", "Alpha One"),
                new EmployeeInfo("E3", "Gamma Three")
        );
        List<IsoWeek> forecastWeeks = List.of(
                new IsoWeek(2026, 30),
                new IsoWeek(2027, 1)
        );
        List<HolidayWeekRecord> forecast = List.of(
                new HolidayWeekRecord(new HolidayWeekKey("E2", 2026, 30), BigDecimal.valueOf(2), "Forecast")
        );
        List<EmployeeInfo> hrcsEmployees = List.of(
                new EmployeeInfo("E1", "Alpha One"),
                new EmployeeInfo("E4", "Delta Four")
        );
        List<HolidayWeekRecord> hrcs = List.of(
                new HolidayWeekRecord(new HolidayWeekKey("E1", 2026, 30), BigDecimal.valueOf(1), "HRCS"),
                new HolidayWeekRecord(new HolidayWeekKey("E4", 2026, 30), BigDecimal.valueOf(5), "HRCS")
        );

        Path tempDir = Files.createTempDirectory("xlsx-report-test-");
        Path reportFile = tempDir.resolve("report.xlsx");
        writer.write(reportFile, forecastEmployees, forecastWeeks, forecast, hrcsEmployees, hrcs);

        try (XSSFWorkbook workbook = new XSSFWorkbook(Files.newInputStream(reportFile))) {
            var sheet = workbook.getSheet("reconciliation");

            assertThat(sheet.getRow(0).getCell(0).getStringCellValue()).isEmpty();
            assertThat(sheet.getRow(0).getCell(1).getStringCellValue()).isEmpty();
            assertThat(sheet.getRow(0).getCell(2).getStringCellValue()).isEqualTo("2026-07-20");
            assertThat(sheet.getRow(0).getCell(4).getStringCellValue()).isEqualTo("2027-01-04");

            assertThat(sheet.getNumMergedRegions()).isEqualTo(2);
            assertThat(sheet.getMergedRegion(0).getFirstRow()).isEqualTo(0);
            assertThat(sheet.getMergedRegion(0).getLastRow()).isEqualTo(0);
            assertThat(sheet.getMergedRegion(0).getFirstColumn()).isEqualTo(2);
            assertThat(sheet.getMergedRegion(0).getLastColumn()).isEqualTo(3);
            assertThat(sheet.getMergedRegion(1).getFirstColumn()).isEqualTo(4);
            assertThat(sheet.getMergedRegion(1).getLastColumn()).isEqualTo(5);

            assertThat(sheet.getRow(1).getCell(0).getStringCellValue()).isEqualTo("Employee Name");
            assertThat(sheet.getRow(1).getCell(1).getStringCellValue()).isEqualTo("Employee ID");
            assertThat(sheet.getRow(1).getCell(2).getStringCellValue()).isEqualTo("2026-W30 Forecast");
            assertThat(sheet.getRow(1).getCell(3).getStringCellValue()).isEqualTo("2026-W30 HRCS");
            assertThat(sheet.getRow(1).getCell(4).getStringCellValue()).isEqualTo("2027-W01 Forecast");
            assertThat(sheet.getRow(1).getCell(5).getStringCellValue()).isEqualTo("2027-W01 HRCS");

            assertThat(sheet.getRow(2).getCell(1).getStringCellValue()).isEqualTo("E2");
            assertThat(sheet.getRow(3).getCell(1).getStringCellValue()).isEqualTo("E1");
            assertThat(sheet.getRow(4).getCell(1).getStringCellValue()).isEqualTo("E3");
            assertThat(sheet.getRow(5).getCell(1).getStringCellValue()).isEqualTo("E4");

            assertThat(sheet.getRow(2).getCell(0).getStringCellValue()).isEqualTo("Beta Two");
            assertThat(sheet.getRow(5).getCell(0).getStringCellValue()).isEqualTo("Delta Four");

            assertThat(sheet.getRow(2).getCell(2).getNumericCellValue()).isEqualTo(2d);
            assertThat(sheet.getRow(2).getCell(3).getNumericCellValue()).isEqualTo(0d);
            assertThat(sheet.getRow(2).getCell(4).getNumericCellValue()).isEqualTo(0d);
            assertThat(sheet.getRow(2).getCell(5).getNumericCellValue()).isEqualTo(0d);

            assertThat(sheet.getRow(3).getCell(2).getNumericCellValue()).isEqualTo(0d);
            assertThat(sheet.getRow(3).getCell(3).getNumericCellValue()).isEqualTo(1d);

            assertThat(sheet.getRow(4).getCell(2).getNumericCellValue()).isEqualTo(0d);
            assertThat(sheet.getRow(4).getCell(3).getNumericCellValue()).isEqualTo(0d);

            assertThat(sheet.getRow(5).getCell(2).getNumericCellValue()).isEqualTo(0d);
            assertThat(sheet.getRow(5).getCell(3).getNumericCellValue()).isEqualTo(5d);

            short red = IndexedColors.ROSE.getIndex();
            assertThat(sheet.getRow(2).getCell(2).getCellStyle().getFillForegroundColor()).isEqualTo(red);
            assertThat(sheet.getRow(2).getCell(3).getCellStyle().getFillForegroundColor()).isEqualTo(red);
            assertThat(sheet.getRow(4).getCell(2).getCellStyle().getFillForegroundColor()).isNotEqualTo(red);
            assertThat(sheet.getRow(4).getCell(3).getCellStyle().getFillForegroundColor()).isNotEqualTo(red);
        }
    }
}

