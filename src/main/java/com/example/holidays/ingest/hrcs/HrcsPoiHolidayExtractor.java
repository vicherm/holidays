package com.example.holidays.ingest.hrcs;

import com.example.holidays.domain.HolidayWeekRecord;
import com.example.holidays.domain.EmployeeInfo;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

@Deprecated(forRemoval = false)
public class HrcsPoiHolidayExtractor implements HrcsHolidayExtractor {

    private final HrcsHtmlHolidayExtractor delegate = new HrcsHtmlHolidayExtractor();

    @Override
    public List<HolidayWeekRecord> extract(List<Path> hrcsWorkbooks) throws IOException {
        return delegate.extract(hrcsWorkbooks);
    }

    @Override
    public List<EmployeeInfo> extractEmployeeInfos(List<Path> hrcsWorkbooks) throws IOException {
        return delegate.extractEmployeeInfos(hrcsWorkbooks);
    }
}
