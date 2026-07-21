# Holidays Reconciliation

Spring Boot application for reconciling employee holiday days per ISO week between two sources:

- **HRCS**: local monthly `.xls` files named like `ps_2026_07.xls`
- **Forecast**: a single Excel file in the same directory

## Current status

This is an initial project skeleton with:

- domain model for weekly holiday records
- source discovery components for HRCS and Forecast files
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

