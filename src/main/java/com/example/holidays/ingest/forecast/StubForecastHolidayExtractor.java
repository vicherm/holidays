package com.example.holidays.ingest.forecast;

import com.example.holidays.domain.HolidayWeekRecord;
import com.example.holidays.domain.EmployeeInfo;
import com.example.holidays.domain.IsoWeek;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Deprecated(forRemoval = false)
public class StubForecastHolidayExtractor implements ForecastHolidayExtractor {

    private static final Logger log = LoggerFactory.getLogger(StubForecastHolidayExtractor.class);

    @Override
    public List<HolidayWeekRecord> extract(Path forecastWorkbook) throws IOException {
        // Parser implementation is intentionally deferred until workbook layout is confirmed.
        log.info("Forecast extractor stub invoked for workbook {}", forecastWorkbook);
        return List.of();
    }

    @Override
    public List<EmployeeInfo> extractEmployeeInfos(Path forecastWorkbook) throws IOException {
        return List.of();
    }

    @Override
    public List<IsoWeek> extractWeekOrder(Path forecastWorkbook) throws IOException {
        return List.of();
    }
}

