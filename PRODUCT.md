# Product Description

## Goal

Build a Java Spring Boot application that reconciles the number of holiday days taken by employees per ISO work week between two data sources.

## Data Sources

### 1) HRCS (primary source)

- Input: local HTML files in `C:\GDC\OBH\dovolene`
- Naming pattern: `ps_YYYY_MM.html` (example: `ps_2026_07.html`)
- Format: each HTML file contains a single table with one header row and employee rows
- Holiday marker: approved holiday is cell value `AAB 08.00`
- Counting rules:
  - count only Monday-Friday
  - ignore Saturday and Sunday
  - aggregate by ISO week
- Implemented parser behavior (v1):
  - reads the first table in each `ps_YYYY_MM.html` file
  - resolves date columns from day values in header cells (for example `Wed. 01`)
  - derives full dates from `YYYY_MM` in file name and header day number
  - reads employee id from the `Employee ID` column
  - normalizes whitespace so `AAB` + newline + `08.00` is treated as `AAB 08.00`

### 2) Forecast (comparison source)

- Input: one Excel file in the same directory (`C:\GDC\OBH\dovolene`)
- File name: `Utilization Planning Tool FY26.xlsx`
- Logical source name: `Forecast`
- Parsing rules:
  - read only sheets named like `P11-W2`
  - optional: process only visible sheets (hidden/very hidden tabs ignored when enabled)
  - one sheet represents one week
  - resolve ISO week from `Week Start Date Current Period`
  - use header row in the `20-23` area and read data rows below it
  - employee data come from column `Member`
  - holiday hours come from column `Non-Worked Hours`
  - include only rows where `Member's Supervisor` contains configured value from `holidays.forecast-supervisor-name` (default `Vicher`)
  - convert holiday hours to holiday days using `8 hours = 1 day`

## Reconciliation Unit

Each source is normalized into records keyed by:

- employee identifier
- ISO year
- ISO week

Value:

- holiday days taken in the week

## Runtime Console Output

After reading source files, the application prints a simple ASCII preview to the console:

- one row per employee
- one column per ISO week found in the loaded data
- cell value = holiday days in that week
- separate tables for `HRCS` and `Forecast`

## XLSX Report Output

The application writes an XLSX reconciliation report with these rules:

- one row per employee
- employee name column is included before employee id
- employee order follows Forecast file order exactly
- employees from Forecast with no holiday stay in the report with zero values
- employees that exist only in HRCS are appended at the end
- only ISO weeks from visible Forecast sheets are included as report columns
- a top header row shows the Monday date for each ISO week
- for each ISO week, two columns are written: `Forecast` first, `HRCS` second
- cells are highlighted red where `Forecast` and `HRCS` values differ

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
- HTML parser: Jsoup
- Excel library: Apache POI (retained for Forecast parsing)

Core components:

- `ingest.hrcs`: HRCS file discovery and parsing
- `ingest.forecast`: Forecast file discovery and parsing
- `reconcile`: key-based comparison and status generation
- `domain`: normalized records and reconciliation results
- `app`: command-line runner for orchestrating a reconciliation run

## Configuration (initial)

Runtime settings are configured in `src/main/resources/application.yml`.

- `holidays.source-dir` (default: `C:/GDC/OBH/dovolene`)
- `holidays.forecast-file-name` (default: `Utilization Planning Tool FY26.xlsx`)
- `holidays.report-file-name` (default: `holiday_reconciliation_report.xlsx`)
- `holidays.forecast-only-visible-sheets` (default: `false`)
- `holidays.forecast-supervisor-name` (default: `Vicher`)

## Scope for next implementation step

1. Generate reconciliation output report (CSV/JSON).
2. Add end-to-end run that writes a report file and run metadata.
3. Expand tests with real HRCS/Forecast fixture workbooks and edge cases around year-boundary ISO weeks.
4. Decide whether reconciliation should use employee id only or employee id + normalized employee name.

## Current assumptions to validate with production files

1. HRCS HTML files contain one table with day columns and an `Employee ID` column.
2. HRCS approved holiday marker is represented as `AAB 08.00` (with optional internal newlines/spaces in HTML text).
3. Forecast reconciliation currently uses employee id extracted from the trailing token in `Member`.

