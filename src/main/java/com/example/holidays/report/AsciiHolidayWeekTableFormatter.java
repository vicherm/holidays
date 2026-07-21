package com.example.holidays.report;

import com.example.holidays.domain.HolidayWeekKey;
import com.example.holidays.domain.HolidayWeekRecord;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class AsciiHolidayWeekTableFormatter {

    public String format(String title, List<HolidayWeekRecord> records) {
        if (records.isEmpty()) {
            return title + System.lineSeparator() + "(no data)";
        }

        List<HolidayWeekKey> orderedWeeks = records.stream()
                .map(HolidayWeekRecord::key)
                .map(key -> new HolidayWeekKey("", key.isoYear(), key.isoWeek()))
                .distinct()
                .sorted(Comparator
                        .comparingInt(HolidayWeekKey::isoYear)
                        .thenComparingInt(HolidayWeekKey::isoWeek))
                .toList();

        Set<String> orderedEmployees = new LinkedHashSet<>(records.stream()
                .map(record -> record.key().employeeId())
                .sorted()
                .toList());

        Map<String, Map<HolidayWeekKey, BigDecimal>> daysByEmployee = new LinkedHashMap<>();
        for (String employeeId : orderedEmployees) {
            daysByEmployee.put(employeeId, new LinkedHashMap<>());
        }

        for (HolidayWeekRecord record : records) {
            HolidayWeekKey weekKey = new HolidayWeekKey("", record.key().isoYear(), record.key().isoWeek());
            daysByEmployee
                    .computeIfAbsent(record.key().employeeId(), ignored -> new LinkedHashMap<>())
                    .merge(weekKey, record.daysTaken(), BigDecimal::add);
        }

        List<String> headers = new ArrayList<>();
        headers.add("Employee");
        orderedWeeks.forEach(week -> headers.add(formatWeek(week)));

        List<List<String>> rows = new ArrayList<>();
        for (String employeeId : orderedEmployees) {
            List<String> row = new ArrayList<>();
            row.add(employeeId);
            Map<HolidayWeekKey, BigDecimal> byWeek = daysByEmployee.get(employeeId);
            for (HolidayWeekKey week : orderedWeeks) {
                row.add(formatDays(byWeek.getOrDefault(week, BigDecimal.ZERO)));
            }
            rows.add(row);
        }

        int[] widths = calculateColumnWidths(headers, rows);
        StringBuilder table = new StringBuilder();
        table.append(title).append(System.lineSeparator());
        table.append(border(widths)).append(System.lineSeparator());
        table.append(renderRow(headers, widths)).append(System.lineSeparator());
        table.append(border(widths)).append(System.lineSeparator());
        for (List<String> row : rows) {
            table.append(renderRow(row, widths)).append(System.lineSeparator());
        }
        table.append(border(widths));
        return table.toString();
    }

    private int[] calculateColumnWidths(List<String> headers, List<List<String>> rows) {
        int[] widths = new int[headers.size()];
        for (int col = 0; col < headers.size(); col++) {
            widths[col] = headers.get(col).length();
        }
        for (List<String> row : rows) {
            for (int col = 0; col < row.size(); col++) {
                widths[col] = Math.max(widths[col], row.get(col).length());
            }
        }
        return widths;
    }

    private String border(int[] widths) {
        StringBuilder border = new StringBuilder();
        border.append('+');
        for (int width : widths) {
            border.append("-").append("-".repeat(width)).append("-+");
        }
        return border.toString();
    }

    private String renderRow(List<String> cells, int[] widths) {
        StringBuilder row = new StringBuilder();
        row.append('|');
        for (int col = 0; col < cells.size(); col++) {
            row.append(' ')
                    .append(padRight(cells.get(col), widths[col]))
                    .append(' ')
                    .append('|');
        }
        return row.toString();
    }

    private String padRight(String value, int width) {
        return value + " ".repeat(width - value.length());
    }

    private String formatWeek(HolidayWeekKey week) {
        return "%d-W%02d".formatted(week.isoYear(), week.isoWeek());
    }

    private String formatDays(BigDecimal days) {
        return days.stripTrailingZeros().toPlainString();
    }
}

