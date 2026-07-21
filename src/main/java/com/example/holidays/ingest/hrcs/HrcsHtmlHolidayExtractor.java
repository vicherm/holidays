package com.example.holidays.ingest.hrcs;

import com.example.holidays.domain.HolidayWeekKey;
import com.example.holidays.domain.EmployeeInfo;
import com.example.holidays.domain.HolidayWeekRecord;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.WeekFields;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class HrcsHtmlHolidayExtractor implements HrcsHolidayExtractor {

    private static final String HRCS_SOURCE_NAME = "HRCS";
    private static final String APPROVED_MARKER = "AAB 08.00";
    private static final Pattern HRCS_FILE_PATTERN = Pattern.compile("ps_(\\d{4})_(\\d{2})\\.html", Pattern.CASE_INSENSITIVE);
    private static final Pattern DAY_PATTERN = Pattern.compile("(\\d{1,2})$");
    private static final WeekFields ISO = WeekFields.ISO;

    private static final Logger log = LoggerFactory.getLogger(HrcsHtmlHolidayExtractor.class);

    @Override
    public List<HolidayWeekRecord> extract(List<Path> hrcsWorkbooks) throws IOException {
        Map<HolidayWeekKey, Integer> dayTotals = new HashMap<>();

        for (Path htmlPath : hrcsWorkbooks) {
            YearMonth fileMonth = parseYearMonthFromFileName(htmlPath.getFileName().toString()).orElse(null);
            if (fileMonth == null) {
                log.warn("Skipping HRCS file with unexpected name format: {}", htmlPath.getFileName());
                continue;
            }
            extractHtmlTable(htmlPath, fileMonth, dayTotals);
        }

        return dayTotals.entrySet().stream()
                .sorted(Comparator
                        .comparing((Map.Entry<HolidayWeekKey, Integer> e) -> e.getKey().employeeId())
                        .thenComparingInt(e -> e.getKey().isoYear())
                        .thenComparingInt(e -> e.getKey().isoWeek()))
                .map(e -> new HolidayWeekRecord(e.getKey(), java.math.BigDecimal.valueOf(e.getValue()), HRCS_SOURCE_NAME))
                .toList();
    }

    @Override
    public List<EmployeeInfo> extractEmployeeInfos(List<Path> hrcsWorkbooks) throws IOException {
        Map<String, EmployeeInfo> byId = new java.util.LinkedHashMap<>();

        for (Path htmlPath : hrcsWorkbooks) {
            YearMonth fileMonth = parseYearMonthFromFileName(htmlPath.getFileName().toString()).orElse(null);
            if (fileMonth == null) {
                continue;
            }
            collectEmployeeInfos(htmlPath, fileMonth, byId);
        }

        return List.copyOf(byId.values());
    }

    private void extractHtmlTable(Path htmlPath, YearMonth fileMonth, Map<HolidayWeekKey, Integer> dayTotals) throws IOException {
        Document document;
        try {
            document = Jsoup.parse(htmlPath.toFile(), "UTF-8");
        } catch (IOException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IOException("Failed to parse HRCS HTML file: " + htmlPath, ex);
        }

        Element table = document.selectFirst("table");
        if (table == null) {
            log.warn("No table found in HRCS HTML file {}", htmlPath.getFileName());
            return;
        }

        Element headerRow = table.selectFirst("tr");
        if (headerRow == null) {
            return;
        }

        HeaderLayout layout = parseHeaderLayout(headerRow, fileMonth);
        if (layout.employeeIdColumn() < 0 || layout.dateByColumn().isEmpty()) {
            log.warn("Unable to detect Employee ID/date columns in HRCS HTML file {}", htmlPath.getFileName());
            return;
        }

        Elements rows = table.select("tr");
        for (int rowIdx = 1; rowIdx < rows.size(); rowIdx++) {
            Element row = rows.get(rowIdx);
            Elements cells = row.select("td");
            if (cells.isEmpty()) {
                continue;
            }

            if (layout.employeeIdColumn() >= cells.size()) {
                continue;
            }
            String employeeId = normalizeSpace(cells.get(layout.employeeIdColumn()).text());
            if (employeeId.isBlank()) {
                continue;
            }

            for (Map.Entry<Integer, LocalDate> entry : layout.dateByColumn().entrySet()) {
                if (entry.getKey() >= cells.size()) {
                    continue;
                }
                LocalDate date = entry.getValue();
                if (isWeekend(date)) {
                    continue;
                }

                String marker = normalizeSpace(cells.get(entry.getKey()).text());
                if (!APPROVED_MARKER.equals(marker)) {
                    continue;
                }

                HolidayWeekKey key = new HolidayWeekKey(
                        employeeId,
                        date.get(ISO.weekBasedYear()),
                        date.get(ISO.weekOfWeekBasedYear())
                );
                dayTotals.merge(key, 1, Integer::sum);
            }
        }
    }

    private void collectEmployeeInfos(Path htmlPath, YearMonth fileMonth, Map<String, EmployeeInfo> byId) throws IOException {
        Document document;
        try {
            document = Jsoup.parse(htmlPath.toFile(), "UTF-8");
        } catch (IOException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IOException("Failed to parse HRCS HTML file: " + htmlPath, ex);
        }

        Element table = document.selectFirst("table");
        if (table == null) {
            return;
        }

        Element headerRow = table.selectFirst("tr");
        if (headerRow == null) {
            return;
        }

        HeaderLayout layout = parseHeaderLayout(headerRow, fileMonth);
        if (layout.employeeIdColumn() < 0 || layout.dateByColumn().isEmpty()) {
            return;
        }

        Elements rows = table.select("tr");
        for (int rowIdx = 1; rowIdx < rows.size(); rowIdx++) {
            Element row = rows.get(rowIdx);
            Elements cells = row.select("td");
            if (cells.isEmpty() || layout.employeeIdColumn() >= cells.size()) {
                continue;
            }

            String employeeId = normalizeSpace(cells.get(layout.employeeIdColumn()).text());
            if (employeeId.isBlank() || byId.containsKey(employeeId)) {
                continue;
            }

            String employeeName = extractEmployeeName(cells, layout);
            byId.put(employeeId, new EmployeeInfo(employeeId, employeeName));
        }
    }

    private HeaderLayout parseHeaderLayout(Element headerRow, YearMonth fileMonth) {
        Elements headers = headerRow.select("th,td");
        int employeeIdColumn = -1;
        int lastNameColumn = -1;
        int firstNameColumn = -1;
        Map<Integer, LocalDate> dateByColumn = new HashMap<>();

        for (int col = 0; col < headers.size(); col++) {
            String headerText = normalizeSpace(headers.get(col).text());
            String normalized = headerText.toLowerCase();

            if (employeeIdColumn < 0 && normalized.contains("employee") && normalized.contains("id")) {
                employeeIdColumn = col;
            }
            if (lastNameColumn < 0 && normalized.contains("last") && normalized.contains("name")) {
                lastNameColumn = col;
            }
            if (firstNameColumn < 0 && normalized.contains("first") && normalized.contains("name")) {
                firstNameColumn = col;
            }

            Matcher dayMatcher = DAY_PATTERN.matcher(headerText);
            if (!dayMatcher.find()) {
                continue;
            }
            int day = Integer.parseInt(dayMatcher.group(1));
            try {
                dateByColumn.put(col, fileMonth.atDay(day));
            } catch (Exception ignored) {
                // Skip invalid day-of-month.
            }
        }

        return new HeaderLayout(employeeIdColumn, lastNameColumn, firstNameColumn, dateByColumn);
    }

    private boolean isWeekend(LocalDate date) {
        return switch (date.getDayOfWeek()) {
            case SATURDAY, SUNDAY -> true;
            default -> false;
        };
    }

    private Optional<YearMonth> parseYearMonthFromFileName(String fileName) {
        Matcher matcher = HRCS_FILE_PATTERN.matcher(fileName);
        if (!matcher.matches()) {
            return Optional.empty();
        }

        int year = Integer.parseInt(matcher.group(1));
        int month = Integer.parseInt(matcher.group(2));
        return Optional.of(YearMonth.of(year, month));
    }

    private String normalizeSpace(String value) {
        if (value == null) {
            return "";
        }
        return value.replaceAll("\\s+", " ").trim();
    }

    private String extractEmployeeName(Elements cells, HeaderLayout layout) {
        if (layout.lastNameColumn() >= 0 && layout.firstNameColumn() >= 0
                && layout.lastNameColumn() < cells.size() && layout.firstNameColumn() < cells.size()) {
            String lastName = normalizeSpace(cells.get(layout.lastNameColumn()).text());
            String firstName = normalizeSpace(cells.get(layout.firstNameColumn()).text());
            String combined = (lastName + ", " + firstName).replaceAll("^, |, $", "").trim();
            if (!combined.isBlank()) {
                return combined;
            }
        }
        return layout.employeeIdColumn() >= 0 && layout.employeeIdColumn() < cells.size()
                ? normalizeSpace(cells.get(layout.employeeIdColumn()).text())
                : "";
    }

    private record HeaderLayout(int employeeIdColumn, int lastNameColumn, int firstNameColumn, Map<Integer, LocalDate> dateByColumn) {
    }
}



