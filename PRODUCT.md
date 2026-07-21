# Product Description

## Goal

Build a Java Spring Boot application that reconciles the number of holiday days taken by employees per ISO work week between two data sources.

## Data Sources

### 1) HRCS (primary source)

- Input: local Excel `.xls` files in `C:\GDC\OBH\dovolene`
- Naming pattern: `ps_YYYY_MM.xls` (example: `ps_2026_07.xls`)
- Holiday marker: approved holiday is cell value `AAB 08.00`
- Counting rules:
  - count only Monday-Friday
  - ignore Saturday and Sunday
  - aggregate by ISO week

### 2) Forecast (comparison source)

- Input: one Excel file in the same directory (`C:\GDC\OBH\dovolene`)
- Logical source name: `Forecast`
- Parsing layout to be finalized once sample file structure is confirmed

## Reconciliation Unit

Each source is normalized into records keyed by:

- employee identifier
- ISO year
- ISO week

Value:

- holiday days taken in the week

## Reconciliation Outcome

For each employee/week key, classify as:

- `MATCH`
- `MISMATCH`
- `MISSING_IN_HRCS`
- `MISSING_IN_FORECAST`

## Initial Technical Design

- Runtime: Java 17+
- Framework: Spring Boot
- Build: Maven
- Excel library: Apache POI

Core components:

- `ingest.hrcs`: HRCS file discovery and parsing
- `ingest.forecast`: Forecast file discovery and parsing
- `reconcile`: key-based comparison and status generation
- `domain`: normalized records and reconciliation results
- `app`: command-line runner for orchestrating a reconciliation run

## Configuration (initial)

- `holidays.source-dir` (default: `C:/GDC/OBH/dovolene`)
- `holidays.forecast-file-name` (default: `Forecast.xls`)

## Scope for next implementation step

1. Implement HRCS worksheet parser and date/employee mapping.
2. Implement Forecast worksheet parser for its concrete layout.
3. Generate reconciliation output report (CSV/JSON).
4. Add tests with sample workbooks, including ISO week edge cases.

