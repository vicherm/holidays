package com.example.holidays.report;

import com.example.holidays.domain.EmployeeInfo;
import com.example.holidays.domain.HolidayWeekRecord;
import com.example.holidays.domain.IsoWeek;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoField;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

@Component
public class ReconciliationXlsxReportWriter {

    private static final DateTimeFormatter FILE_TS = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    public Path write(
            Path outputFile,
            List<EmployeeInfo> forecastEmployees,
            List<IsoWeek> forecastWeeks,
            List<HolidayWeekRecord> forecastRecords,
            List<EmployeeInfo> hrcsEmployees,
            List<HolidayWeekRecord> hrcsRecords
    ) throws IOException {
        List<String> employeeIds = collectEmployees(forecastEmployees, hrcsEmployees, hrcsRecords);
        Map<String, String> employeeNames = buildEmployeeNames(forecastEmployees, hrcsEmployees);
        Map<String, Map<IsoWeek, BigDecimal>> forecastByEmployee = toByEmployeeWeekMap(forecastRecords);
        Map<String, Map<IsoWeek, BigDecimal>> hrcsByEmployee = toByEmployeeWeekMap(hrcsRecords);

        Files.createDirectories(outputFile.getParent());

        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            var sheet = workbook.createSheet("reconciliation");
            CellStyle headerStyle = createHeaderStyle(workbook);
            CellStyle diffStyle = createDiffStyle(workbook);

            Row weekHeader = sheet.createRow(0);
            createHeaderCell(weekHeader, 0, "", headerStyle);
            createHeaderCell(weekHeader, 1, "", headerStyle);

            Row header = sheet.createRow(1);
            createHeaderCell(header, 0, "Employee Name", headerStyle);
            createHeaderCell(header, 1, "Employee ID", headerStyle);

            int col = 2;
            for (IsoWeek week : forecastWeeks) {
                createHeaderCell(weekHeader, col, formatWeekStartDate(week), headerStyle);
                createHeaderCell(weekHeader, col + 1, "", headerStyle);
                sheet.addMergedRegion(new CellRangeAddress(0, 0, col, col + 1));
                createHeaderCell(header, col++, formatWeek(week) + " Forecast", headerStyle);
                createHeaderCell(header, col++, formatWeek(week) + " HRCS", headerStyle);
            }

            int rowIndex = 2;
            for (String employeeId : employeeIds) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(employeeNames.getOrDefault(employeeId, employeeId));
                row.createCell(1).setCellValue(employeeId);

                col = 2;
                for (IsoWeek week : forecastWeeks) {
                    BigDecimal forecast = forecastByEmployee.getOrDefault(employeeId, Map.of()).getOrDefault(week, BigDecimal.ZERO);
                    BigDecimal hrcs = hrcsByEmployee.getOrDefault(employeeId, Map.of()).getOrDefault(week, BigDecimal.ZERO);

                    Cell forecastCell = row.createCell(col++);
                    forecastCell.setCellValue(forecast.doubleValue());
                    Cell hrcsCell = row.createCell(col++);
                    hrcsCell.setCellValue(hrcs.doubleValue());

                    if (forecast.compareTo(hrcs) != 0) {
                        forecastCell.setCellStyle(diffStyle);
                        hrcsCell.setCellStyle(diffStyle);
                    }
                }
            }

            for (int c = 0; c < 2 + forecastWeeks.size() * 2; c++) {
                sheet.autoSizeColumn(c);
            }

            Path actualOutput = writeWorkbook(workbook, outputFile);
            return actualOutput;
        }
    }

    private Path writeWorkbook(XSSFWorkbook workbook, Path outputFile) throws IOException {
        try (OutputStream outputStream = Files.newOutputStream(outputFile)) {
            workbook.write(outputStream);
            return outputFile;
        } catch (FileSystemException locked) {
            Path fallback = withTimestampSuffix(outputFile);
            try (OutputStream outputStream = Files.newOutputStream(fallback)) {
                workbook.write(outputStream);
                return fallback;
            }
        }
    }

    private Path withTimestampSuffix(Path outputFile) {
        String fileName = outputFile.getFileName().toString();
        int dot = fileName.lastIndexOf('.');
        String base = dot > 0 ? fileName.substring(0, dot) : fileName;
        String ext = dot > 0 ? fileName.substring(dot) : "";
        String stamped = base + "_" + LocalDateTime.now().format(FILE_TS) + ext;
        return outputFile.resolveSibling(stamped);
    }

    private List<String> collectEmployees(List<EmployeeInfo> forecastEmployees, List<EmployeeInfo> hrcsEmployees, List<HolidayWeekRecord> hrcsRecords) {
        LinkedHashSet<String> ordered = new LinkedHashSet<>();
        for (EmployeeInfo employee : forecastEmployees) {
            ordered.add(employee.employeeId());
        }

        Set<String> forecastSet = new LinkedHashSet<>(ordered);
        for (EmployeeInfo employee : hrcsEmployees) {
            if (!forecastSet.contains(employee.employeeId())) {
                ordered.add(employee.employeeId());
            }
        }

        // Safety net: include any HRCS id that appears only in aggregated records.
        for (EmployeeInfo employee : hrcsEmployees) {
            forecastSet.add(employee.employeeId());
        }

        List<String> hrcsOnly = hrcsRecords.stream()
                .map(record -> record.key().employeeId())
                .filter(id -> !forecastSet.contains(id))
                .distinct()
                .toList();

        ordered.addAll(hrcsOnly);
        return new ArrayList<>(ordered);
    }

    private Map<String, String> buildEmployeeNames(List<EmployeeInfo> forecastEmployees, List<EmployeeInfo> hrcsEmployees) {
        Map<String, String> names = new LinkedHashMap<>();
        for (EmployeeInfo employee : forecastEmployees) {
            names.putIfAbsent(employee.employeeId(), normalizeName(employee));
        }
        for (EmployeeInfo employee : hrcsEmployees) {
            names.putIfAbsent(employee.employeeId(), normalizeName(employee));
        }
        return names;
    }

    private String normalizeName(EmployeeInfo employee) {
        String name = employee.employeeName() == null ? "" : employee.employeeName().trim();
        return name.isBlank() ? employee.employeeId() : name;
    }

    private Map<String, Map<IsoWeek, BigDecimal>> toByEmployeeWeekMap(List<HolidayWeekRecord> records) {
        return records.stream().collect(Collectors.groupingBy(
                record -> record.key().employeeId(),
                Collectors.groupingBy(
                        record -> new IsoWeek(record.key().isoYear(), record.key().isoWeek()),
                        Collectors.mapping(HolidayWeekRecord::daysTaken,
                                Collectors.reducing(BigDecimal.ZERO, BigDecimal::add))
                )
        ));
    }

    private String formatWeek(IsoWeek week) {
        return "%d-W%02d".formatted(week.isoYear(), week.isoWeek());
    }

    private String formatWeekStartDate(IsoWeek week) {
        LocalDate monday = LocalDate.of(week.isoYear(), 1, 4)
                .with(IsoFields.WEEK_BASED_YEAR, week.isoYear())
                .with(IsoFields.WEEK_OF_WEEK_BASED_YEAR, week.isoWeek())
                .with(ChronoField.DAY_OF_WEEK, 1);
        return monday.toString();
    }

    private CellStyle createHeaderStyle(XSSFWorkbook workbook) {
        CellStyle style = workbook.createCellStyle();
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return style;
    }

    private CellStyle createDiffStyle(XSSFWorkbook workbook) {
        CellStyle style = workbook.createCellStyle();
        style.setFillForegroundColor(IndexedColors.ROSE.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return style;
    }

    private void createHeaderCell(Row row, int column, String value, CellStyle style) {
        Cell cell = row.createCell(column);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }
}

