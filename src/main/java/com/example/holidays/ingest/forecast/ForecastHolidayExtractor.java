package com.example.holidays.ingest.forecast;

import com.example.holidays.domain.HolidayWeekRecord;
import com.example.holidays.domain.EmployeeInfo;
import com.example.holidays.domain.IsoWeek;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public interface ForecastHolidayExtractor {

    List<HolidayWeekRecord> extract(Path forecastWorkbook) throws IOException;

    List<EmployeeInfo> extractEmployeeInfos(Path forecastWorkbook) throws IOException;

    List<IsoWeek> extractWeekOrder(Path forecastWorkbook) throws IOException;
}

