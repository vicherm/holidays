# Holidays Reconciliation

Spring Boot application for reconciling employee holiday days per ISO week between two sources:

- **HRCS**: local monthly `.html` files named like `ps_2026_07.html` (single table per file)
- **Forecast**: `Utilization Planning Tool FY26.xlsx` in the same directory

## Current status

This is an initial project skeleton with:

- domain model for weekly holiday records
- source discovery components for HRCS and Forecast files
- HRCS parser implementation for `AAB 08.00` weekday counting by ISO week
- Forecast parser implementation for weekly `P*-W*` sheets filtered to supervisor `Vicher`
- console ASCII table preview with one row per employee and one column per ISO week
- XLSX reconciliation report with employee name column, visible Forecast weeks, a top Monday-date row per ISO week, and red mismatch highlighting
- reconciliation service with status classification
- Spring Boot runner wired for future source parser integration

## Build and test

```powershell
mvn test
```

## Run

```powershell
mvn spring-boot:run
```

## Configuration

Configuration is stored in `src/main/resources/application.yml`:

- `holidays.source-dir`
- `holidays.forecast-file-name`
- `holidays.report-file-name`
- `holidays.forecast-only-visible-sheets`
- `holidays.forecast-supervisor-name`
- `holidays.runner.enabled`

