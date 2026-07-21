package com.example.holidays.ingest.forecast;

import com.example.holidays.domain.HolidayWeekKey;
import com.example.holidays.domain.EmployeeInfo;
import com.example.holidays.domain.HolidayWeekRecord;
import com.example.holidays.domain.IsoWeek;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.WeekFields;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ForecastPoiHolidayExtractor implements ForecastHolidayExtractor {

    private static final Logger log = LoggerFactory.getLogger(ForecastPoiHolidayExtractor.class);
    private static final String FORECAST_SOURCE_NAME = "Forecast";
    private static final Pattern WEEK_SHEET_PATTERN = Pattern.compile("P\\d+-W\\d+", Pattern.CASE_INSENSITIVE);
    private static final Pattern EMPLOYEE_ID_PATTERN = Pattern.compile("(LPS\\d+|\\d+)$", Pattern.CASE_INSENSITIVE);
    private static final BigDecimal HOURS_PER_DAY = BigDecimal.valueOf(8);
    private static final WeekFields ISO = WeekFields.ISO;
    private static final List<DateTimeFormatter> DATE_FORMATTERS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("M/d/uuuu"),
            DateTimeFormatter.ofPattern("d/M/uuuu"),
            DateTimeFormatter.ofPattern("d.M.uuuu")
    );

    private final DataFormatter dataFormatter = new DataFormatter(Locale.ROOT);

    @Value("${holidays.forecast-only-visible-sheets:false}")
    private boolean forecastOnlyVisibleSheets;

    @Value("${holidays.forecast-supervisor-name:Vicher}")
    private String forecastSupervisorName = "Vicher";

    @Override
    public List<HolidayWeekRecord> extract(Path forecastWorkbook) throws IOException {
        Map<HolidayWeekKey, BigDecimal> totals = new HashMap<>();

        try (var inputStream = Files.newInputStream(forecastWorkbook);
             Workbook workbook = WorkbookFactory.create(inputStream)) {
            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                Sheet sheet = workbook.getSheetAt(i);
                if (!shouldProcessSheet(workbook, i, sheet)) {
                    continue;
                }
                parseWeekSheet(sheet, totals);
            }
        } catch (IOException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IOException("Failed to parse Forecast workbook: " + forecastWorkbook, ex);
        }

        return totals.entrySet().stream()
                .sorted(Comparator
                        .comparing((Map.Entry<HolidayWeekKey, BigDecimal> e) -> e.getKey().employeeId())
                        .thenComparingInt(e -> e.getKey().isoYear())
                        .thenComparingInt(e -> e.getKey().isoWeek()))
                .map(entry -> new HolidayWeekRecord(entry.getKey(), entry.getValue().stripTrailingZeros(), FORECAST_SOURCE_NAME))
                .toList();
    }

    @Override
    public List<EmployeeInfo> extractEmployeeInfos(Path forecastWorkbook) throws IOException {
        Map<String, EmployeeInfo> employeeOrder = new java.util.LinkedHashMap<>();

        try (var inputStream = Files.newInputStream(forecastWorkbook);
             Workbook workbook = WorkbookFactory.create(inputStream)) {
            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                Sheet sheet = workbook.getSheetAt(i);
                if (!shouldProcessSheet(workbook, i, sheet)) {
                    continue;
                }
                parseWeekSheetEmployeeOrder(sheet, employeeOrder);
            }
        } catch (IOException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IOException("Failed to parse Forecast workbook: " + forecastWorkbook, ex);
        }

        return List.copyOf(employeeOrder.values());
    }

    @Override
    public List<IsoWeek> extractWeekOrder(Path forecastWorkbook) throws IOException {
        List<IsoWeek> weekOrder = new java.util.ArrayList<>();

        try (var inputStream = Files.newInputStream(forecastWorkbook);
             Workbook workbook = WorkbookFactory.create(inputStream)) {
            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                Sheet sheet = workbook.getSheetAt(i);
                if (!WEEK_SHEET_PATTERN.matcher(sheet.getSheetName()).matches()) {
                    continue;
                }
                if (workbook.isSheetHidden(i) || workbook.isSheetVeryHidden(i)) {
                    continue;
                }
                IsoWeek week = extractWeekFromSheet(sheet);
                if (week != null && !weekOrder.contains(week)) {
                    weekOrder.add(week);
                }
            }
        } catch (IOException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IOException("Failed to parse Forecast workbook: " + forecastWorkbook, ex);
        }

        return List.copyOf(weekOrder);
    }

    private boolean shouldProcessSheet(Workbook workbook, int sheetIndex, Sheet sheet) {
        if (forecastOnlyVisibleSheets && (workbook.isSheetHidden(sheetIndex) || workbook.isSheetVeryHidden(sheetIndex))) {
            return false;
        }
        return WEEK_SHEET_PATTERN.matcher(sheet.getSheetName()).matches();
    }

    private void parseWeekSheet(Sheet sheet, Map<HolidayWeekKey, BigDecimal> totals) {
        Integer headerRowIndex = findHeaderRowIndex(sheet);
        if (headerRowIndex == null) {
            log.warn("Skipping Forecast sheet {} because the header row was not found", sheet.getSheetName());
            return;
        }

        Row headerRow = sheet.getRow(headerRowIndex);
        if (headerRow == null) {
            return;
        }

        Integer memberColumn = findColumnIndex(headerRow, "Member");
        Integer supervisorColumn = findColumnIndex(headerRow, "Member's Supervisor");
        Integer holidayHoursColumn = findColumnIndex(headerRow, "Non-Worked Hours");
        if (memberColumn == null || supervisorColumn == null || holidayHoursColumn == null) {
            log.warn("Skipping Forecast sheet {} because required columns are missing", sheet.getSheetName());
            return;
        }

        LocalDate weekStartDate = readWeekStartDate(sheet);
        if (weekStartDate == null) {
            log.warn("Skipping Forecast sheet {} because week start date could not be resolved", sheet.getSheetName());
            return;
        }

        for (int rowIndex = headerRowIndex + 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
            Row row = sheet.getRow(rowIndex);
            if (row == null) {
                continue;
            }

            String member = getText(row.getCell(memberColumn));
            if (member.isBlank() || isSummaryRow(member)) {
                continue;
            }

            String supervisor = getText(row.getCell(supervisorColumn));
            if (!matchesConfiguredSupervisor(supervisor)) {
                continue;
            }

            BigDecimal holidayHours = getNumeric(row.getCell(holidayHoursColumn));
            if (holidayHours == null || holidayHours.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            String employeeId = extractEmployeeId(member);
            BigDecimal holidayDays = holidayHours.divide(HOURS_PER_DAY, 4, RoundingMode.HALF_UP);
            HolidayWeekKey key = new HolidayWeekKey(
                    employeeId,
                    weekStartDate.get(ISO.weekBasedYear()),
                    weekStartDate.get(ISO.weekOfWeekBasedYear())
            );
            totals.merge(key, holidayDays, BigDecimal::add);
        }
    }

    private void parseWeekSheetEmployeeOrder(Sheet sheet, Map<String, EmployeeInfo> employeeOrder) {
        Integer headerRowIndex = findHeaderRowIndex(sheet);
        if (headerRowIndex == null) {
            return;
        }

        Row headerRow = sheet.getRow(headerRowIndex);
        if (headerRow == null) {
            return;
        }

        Integer memberColumn = findColumnIndex(headerRow, "Member");
        Integer supervisorColumn = findColumnIndex(headerRow, "Member's Supervisor");
        if (memberColumn == null || supervisorColumn == null) {
            return;
        }

        for (int rowIndex = headerRowIndex + 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
            Row row = sheet.getRow(rowIndex);
            if (row == null) {
                continue;
            }

            String member = getText(row.getCell(memberColumn));
            if (member.isBlank() || isSummaryRow(member)) {
                continue;
            }

            String supervisor = getText(row.getCell(supervisorColumn));
            if (!matchesConfiguredSupervisor(supervisor)) {
                continue;
            }

            String employeeId = extractEmployeeId(member);
            employeeOrder.putIfAbsent(employeeId, new EmployeeInfo(employeeId, extractEmployeeName(member)));
        }
    }

    private IsoWeek extractWeekFromSheet(Sheet sheet) {
        LocalDate weekStartDate = readWeekStartDate(sheet);
        if (weekStartDate == null) {
            return null;
        }
        return new IsoWeek(weekStartDate.get(ISO.weekBasedYear()), weekStartDate.get(ISO.weekOfWeekBasedYear()));
    }

    private Integer findHeaderRowIndex(Sheet sheet) {
        for (int rowIndex = 19; rowIndex <= 22; rowIndex++) {
            Row row = sheet.getRow(rowIndex);
            if (row == null) {
                continue;
            }
            boolean hasMember = findColumnIndex(row, "Member") != null;
            boolean hasSupervisor = findColumnIndex(row, "Member's Supervisor") != null;
            boolean hasHours = findColumnIndex(row, "Non-Worked Hours") != null;
            if (hasMember && hasSupervisor && hasHours) {
                return rowIndex;
            }
        }
        return null;
    }

    private Integer findColumnIndex(Row row, String expectedHeader) {
        short firstCellNum = row.getFirstCellNum();
        short lastCellNum = row.getLastCellNum();
        if (firstCellNum < 0 || lastCellNum < 0) {
            return null;
        }
        for (int cellIndex = firstCellNum; cellIndex < lastCellNum; cellIndex++) {
            if (expectedHeader.equals(getText(row.getCell(cellIndex)))) {
                return cellIndex;
            }
        }
        return null;
    }

    private LocalDate readWeekStartDate(Sheet sheet) {
        for (int rowIndex = 0; rowIndex < 10; rowIndex++) {
            Row row = sheet.getRow(rowIndex);
            if (row == null) {
                continue;
            }
            if (!getText(row.getCell(0)).contains("Week Start Date Current Period")) {
                continue;
            }
            Cell dateCell = row.getCell(1);
            if (dateCell == null) {
                return null;
            }
            LocalDate excelDate = getDate(dateCell);
            if (excelDate != null) {
                return excelDate;
            }
            String text = getText(dateCell);
            if (text.isBlank()) {
                return null;
            }
            for (DateTimeFormatter formatter : DATE_FORMATTERS) {
                try {
                    return LocalDate.parse(text, formatter);
                } catch (DateTimeParseException ignored) {
                    // Try next supported date format.
                }
            }
            return null;
        }
        return null;
    }

    private LocalDate getDate(Cell cell) {
        if (cell == null) {
            return null;
        }

        if (cell.getCellType() == org.apache.poi.ss.usermodel.CellType.NUMERIC) {
            return DateUtil.getLocalDateTime(cell.getNumericCellValue()).toLocalDate();
        }

        if (cell.getCellType() == org.apache.poi.ss.usermodel.CellType.FORMULA) {
            if (cell.getCachedFormulaResultType() == org.apache.poi.ss.usermodel.CellType.NUMERIC) {
                return DateUtil.getLocalDateTime(cell.getNumericCellValue()).toLocalDate();
            }
        }

        return null;
    }

    private String extractEmployeeId(String member) {
        var matcher = EMPLOYEE_ID_PATTERN.matcher(member.trim());
        if (matcher.find()) {
            return matcher.group(1);
        }
        return member.trim();
    }

    private String extractEmployeeName(String member) {
        String normalized = normalizeText(member);
        var matcher = EMPLOYEE_ID_PATTERN.matcher(normalized);
        if (matcher.find()) {
            String name = normalized.substring(0, matcher.start()).trim();
            if (name.endsWith(",")) {
                name = name.substring(0, name.length() - 1).trim();
            }
            return name;
        }
        return normalized;
    }

    private String getText(Cell cell) {
        if (cell == null) {
            return "";
        }

        if (cell.getCellType() == org.apache.poi.ss.usermodel.CellType.FORMULA) {
            return switch (cell.getCachedFormulaResultType()) {
                case STRING -> normalizeText(cell.getStringCellValue());
                case NUMERIC -> normalizeText(dataFormatter.formatRawCellContents(
                        cell.getNumericCellValue(),
                        cell.getCellStyle().getDataFormat(),
                        cell.getCellStyle().getDataFormatString()
                ));
                case BOOLEAN -> Boolean.toString(cell.getBooleanCellValue());
                default -> "";
            };
        }

        return normalizeText(dataFormatter.formatCellValue(cell));
    }

    private String normalizeText(String text) {
        if (text == null) {
            return "";
        }
        return text.replaceAll("\\s+", " ").trim();
    }

    private BigDecimal getNumeric(Cell cell) {
        if (cell == null) {
            return null;
        }

        if (cell.getCellType() == org.apache.poi.ss.usermodel.CellType.NUMERIC) {
            return BigDecimal.valueOf(cell.getNumericCellValue()).setScale(4, RoundingMode.HALF_UP);
        }

        if (cell.getCellType() == org.apache.poi.ss.usermodel.CellType.FORMULA) {
            if (cell.getCachedFormulaResultType() == org.apache.poi.ss.usermodel.CellType.NUMERIC) {
                return BigDecimal.valueOf(cell.getNumericCellValue()).setScale(4, RoundingMode.HALF_UP);
            }
        }

        String text = getText(cell);
        if (text.isBlank() || "-".equals(text)) {
            return null;
        }
        try {
            return new BigDecimal(text).setScale(4, RoundingMode.HALF_UP);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private boolean isSummaryRow(String member) {
        String normalized = member.trim().toUpperCase(Locale.ROOT);
        return normalized.equals("TOTAL") || normalized.equals("DELTA") || normalized.equals("GRAND TOTAL");
    }

    private boolean matchesConfiguredSupervisor(String supervisorCellValue) {
        String filter = normalizeText(forecastSupervisorName).toLowerCase(Locale.ROOT);
        if (filter.isBlank()) {
            return true;
        }
        return normalizeText(supervisorCellValue).toLowerCase(Locale.ROOT).contains(filter);
    }
}




