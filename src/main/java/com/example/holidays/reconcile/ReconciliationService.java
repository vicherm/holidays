package com.example.holidays.reconcile;

import com.example.holidays.domain.HolidayWeekKey;
import com.example.holidays.domain.HolidayWeekRecord;
import com.example.holidays.domain.ReconciliationResult;
import com.example.holidays.domain.ReconciliationStatus;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.springframework.stereotype.Service;

@Service
public class ReconciliationService {

    public List<ReconciliationResult> reconcile(
            List<HolidayWeekRecord> hrcsRecords,
            List<HolidayWeekRecord> forecastRecords
    ) {
        Map<HolidayWeekKey, BigDecimal> hrcsByKey = toMap(hrcsRecords);
        Map<HolidayWeekKey, BigDecimal> forecastByKey = toMap(forecastRecords);

        TreeSet<HolidayWeekKey> allKeys = new TreeSet<>(
                java.util.Comparator
                        .comparing(HolidayWeekKey::employeeId)
                        .thenComparingInt(HolidayWeekKey::isoYear)
                        .thenComparingInt(HolidayWeekKey::isoWeek)
        );
        allKeys.addAll(hrcsByKey.keySet());
        allKeys.addAll(forecastByKey.keySet());

        List<ReconciliationResult> results = new ArrayList<>();
        for (HolidayWeekKey key : allKeys) {
            BigDecimal hrcs = hrcsByKey.get(key);
            BigDecimal forecast = forecastByKey.get(key);
            ReconciliationStatus status = classify(hrcs, forecast);
            results.add(new ReconciliationResult(key, hrcs, forecast, status));
        }

        return results;
    }

    private Map<HolidayWeekKey, BigDecimal> toMap(List<HolidayWeekRecord> records) {
        Map<HolidayWeekKey, BigDecimal> byKey = new HashMap<>();
        for (HolidayWeekRecord record : records) {
            byKey.merge(record.key(), record.daysTaken(), BigDecimal::add);
        }
        return byKey;
    }

    private ReconciliationStatus classify(BigDecimal hrcs, BigDecimal forecast) {
        if (hrcs == null) {
            return ReconciliationStatus.MISSING_IN_HRCS;
        }
        if (forecast == null) {
            return ReconciliationStatus.MISSING_IN_FORECAST;
        }
        return hrcs.compareTo(forecast) == 0
                ? ReconciliationStatus.MATCH
                : ReconciliationStatus.MISMATCH;
    }
}

