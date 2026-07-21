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

Default data directory is `C:/GDC/OBH/dovolene`. Override with environment variables:

- `HOLIDAYS_SOURCE_DIR`
- `HOLIDAYS_FORECAST_FILE_NAME`
- `HOLIDAYS_RUNNER_ENABLED`

