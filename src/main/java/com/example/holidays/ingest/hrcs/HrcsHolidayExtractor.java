package com.example.holidays.ingest.hrcs;

import com.example.holidays.domain.HolidayWeekRecord;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public interface HrcsHolidayExtractor {

    List<HolidayWeekRecord> extract(List<Path> hrcsWorkbooks) throws IOException;
}

