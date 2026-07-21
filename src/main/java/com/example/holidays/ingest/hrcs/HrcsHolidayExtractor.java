package com.example.holidays.ingest.hrcs;

import com.example.holidays.domain.HolidayWeekRecord;
import com.example.holidays.domain.EmployeeInfo;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public interface HrcsHolidayExtractor {

    List<HolidayWeekRecord> extract(List<Path> hrcsWorkbooks) throws IOException;

    List<EmployeeInfo> extractEmployeeInfos(List<Path> hrcsWorkbooks) throws IOException;
}

