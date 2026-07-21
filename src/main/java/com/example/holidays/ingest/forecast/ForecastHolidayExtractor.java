package com.example.holidays.ingest.forecast;

import com.example.holidays.domain.HolidayWeekRecord;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public interface ForecastHolidayExtractor {

    List<HolidayWeekRecord> extract(Path forecastWorkbook) throws IOException;

    List<String> extractEmployeeOrder(Path forecastWorkbook) throws IOException;
}

