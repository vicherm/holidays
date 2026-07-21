package com.example.holidays.report;

import com.example.holidays.domain.HolidayWeekKey;
import com.example.holidays.domain.HolidayWeekRecord;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

@Component
public class ReconciliationXlsxReportWriter {

    public Path write(
            Path outputFile,
            List<String> forecastEmployeeOrder,
            List<HolidayWeekRecord> forecastRecords,
            List<HolidayWeekRecord> hrcsRecords
    ) throws IOException {
        List<WeekKey> weekColumns = collectWeeks(forecastRecords, hrcsRecords);
        List<String> employeeOrder = collectEmployees(forecastEmployeeOrder, hrcsRecords);

        Map<String, Map<WeekKey, BigDecimal>> forecastByEmployee = toByEmployeeWeekMap(forecastRecords);
        Map<String, Map<WeekKey, BigDecimal>> hrcsByEmployee = toByEmployeeWeekMap(hrcsRecords);

        Files.createDirectories(outputFile.getParent());

        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            var sheet = workbook.createSheet("reconciliation");
            CellStyle headerStyle = createHeaderStyle(workbook);

            Row header = sheet.createRow(0);
            createHeaderCell(header, 0, "Employee", headerStyle);

            int col = 1;
            for (WeekKey week : weekColumns) {
                createHeaderCell(header, col++, formatWeek(week) + " Forecast", headerStyle);
                createHeaderCell(header, col++, formatWeek(week) + " HRCS", headerStyle);
            }

            int rowIndex = 1;
            for (String employeeId : employeeOrder) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(employeeId);

                col = 1;
                for (WeekKey week : weekColumns) {
                    BigDecimal forecast = forecastByEmployee
                            .getOrDefault(employeeId, Map.of())
                            .getOrDefault(week, BigDecimal.ZERO);
                    BigDecimal hrcs = hrcsByEmployee
                            .getOrDefault(employeeId, Map.of())
                            .getOrDefault(week, BigDecimal.ZERO);

                    row.createCell(col++).setCellValue(forecast.doubleValue());
                    row.createCell(col++).setCellValue(hrcs.doubleValue());
                }
            }

            for (int c = 0; c <= weekColumns.size() * 2; c++) {
                sheet.autoSizeColumn(c);
            }

            try (OutputStream outputStream = Files.newOutputStream(outputFile)) {
                workbook.write(outputStream);
            }
        }

        return outputFile;
    }

    private List<String> collectEmployees(List<String> forecastEmployeeOrder, List<HolidayWeekRecord> hrcsRecords) {
        LinkedHashSet<String> ordered = new LinkedHashSet<>(forecastEmployeeOrder);

        Set<String> forecastSet = new LinkedHashSet<>(forecastEmployeeOrder);
        List<String> hrcsOnly = hrcsRecords.stream()
                .map(record -> record.key().employeeId())
                .filter(id -> !forecastSet.contains(id))
                .distinct()
                .sorted()
                .toList();

        ordered.addAll(hrcsOnly);
        return new ArrayList<>(ordered);
    }

    private List<WeekKey> collectWeeks(List<HolidayWeekRecord> forecastRecords, List<HolidayWeekRecord> hrcsRecords) {
        return java.util.stream.Stream.concat(forecastRecords.stream(), hrcsRecords.stream())
                .map(record -> new WeekKey(record.key().isoYear(), record.key().isoWeek()))
                .distinct()
                .sorted(Comparator.comparingInt(WeekKey::isoYear).thenComparingInt(WeekKey::isoWeek))
                .toList();
    }

    private Map<String, Map<WeekKey, BigDecimal>> toByEmployeeWeekMap(List<HolidayWeekRecord> records) {
        return records.stream().collect(Collectors.groupingBy(
                record -> record.key().employeeId(),
                Collectors.groupingBy(
                        record -> new WeekKey(record.key().isoYear(), record.key().isoWeek()),
                        Collectors.mapping(HolidayWeekRecord::daysTaken,
                                Collectors.reducing(BigDecimal.ZERO, BigDecimal::add))
                )
        ));
    }

    private String formatWeek(WeekKey week) {
        return "%d-W%02d".formatted(week.isoYear(), week.isoWeek());
    }

    private CellStyle createHeaderStyle(XSSFWorkbook workbook) {
        CellStyle style = workbook.createCellStyle();
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return style;
    }

    private void createHeaderCell(Row row, int column, String value, CellStyle style) {
        Cell cell = row.createCell(column);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }

    private record WeekKey(int isoYear, int isoWeek) {
    }
}

