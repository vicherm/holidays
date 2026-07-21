package com.example.holidays.ingest.hrcs;

import com.example.holidays.domain.HolidayWeekRecord;
import com.example.holidays.domain.EmployeeInfo;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Deprecated(forRemoval = false)
public class StubHrcsHolidayExtractor implements HrcsHolidayExtractor {

    private static final Logger log = LoggerFactory.getLogger(StubHrcsHolidayExtractor.class);

    @Override
    public List<HolidayWeekRecord> extract(List<Path> hrcsWorkbooks) throws IOException {
        // Parser implementation is intentionally deferred until workbook layout is confirmed.
        log.info("HRCS extractor stub invoked for {} workbook(s)", hrcsWorkbooks.size());
        return List.of();
    }

    @Override
    public List<EmployeeInfo> extractEmployeeInfos(List<Path> hrcsWorkbooks) throws IOException {
        return List.of();
    }
}

