package com.example.holidays.app;

import com.example.holidays.config.ReconciliationProperties;
import com.example.holidays.domain.EmployeeInfo;
import com.example.holidays.domain.HolidayWeekRecord;
import com.example.holidays.domain.IsoWeek;
import com.example.holidays.domain.ReconciliationStatus;
import com.example.holidays.ingest.forecast.ForecastHolidayExtractor;
import com.example.holidays.ingest.forecast.ForecastWorkbookLocator;
import com.example.holidays.ingest.hrcs.HrcsHolidayExtractor;
import com.example.holidays.ingest.hrcs.HrcsWorkbookScanner;
import com.example.holidays.report.AsciiHolidayWeekTableFormatter;
import com.example.holidays.report.ReconciliationXlsxReportWriter;
import com.example.holidays.reconcile.ReconciliationService;
import java.nio.file.Path;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "holidays.runner.enabled", havingValue = "true", matchIfMissing = true)
public class ReconciliationRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationRunner.class);

    private final ReconciliationProperties properties;
    private final HrcsWorkbookScanner hrcsWorkbookScanner;
    private final HrcsHolidayExtractor hrcsHolidayExtractor;
    private final ForecastWorkbookLocator forecastWorkbookLocator;
    private final ForecastHolidayExtractor forecastHolidayExtractor;
    private final AsciiHolidayWeekTableFormatter asciiHolidayWeekTableFormatter;
    private final ReconciliationXlsxReportWriter reconciliationXlsxReportWriter;
    private final ReconciliationService reconciliationService;

    public ReconciliationRunner(
            ReconciliationProperties properties,
            HrcsWorkbookScanner hrcsWorkbookScanner,
            HrcsHolidayExtractor hrcsHolidayExtractor,
            ForecastWorkbookLocator forecastWorkbookLocator,
            ForecastHolidayExtractor forecastHolidayExtractor,
            AsciiHolidayWeekTableFormatter asciiHolidayWeekTableFormatter,
            ReconciliationXlsxReportWriter reconciliationXlsxReportWriter,
            ReconciliationService reconciliationService
    ) {
        this.properties = properties;
        this.hrcsWorkbookScanner = hrcsWorkbookScanner;
        this.hrcsHolidayExtractor = hrcsHolidayExtractor;
        this.forecastWorkbookLocator = forecastWorkbookLocator;
        this.forecastHolidayExtractor = forecastHolidayExtractor;
        this.asciiHolidayWeekTableFormatter = asciiHolidayWeekTableFormatter;
        this.reconciliationXlsxReportWriter = reconciliationXlsxReportWriter;
        this.reconciliationService = reconciliationService;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        Path sourceDir = Path.of(properties.sourceDir());

        List<Path> hrcsFiles = hrcsWorkbookScanner.listHrcsFiles(sourceDir);
        var hrcsRecords = hrcsHolidayExtractor.extract(hrcsFiles);

        var forecastWorkbook = forecastWorkbookLocator.locate(sourceDir, properties.forecastFileName());
        var forecastRecords = forecastWorkbook
                .map(path -> {
                    try {
                        return forecastHolidayExtractor.extract(path);
                    } catch (Exception ex) {
                        log.error("Failed to read Forecast workbook {}", path, ex);
                        return List.<HolidayWeekRecord>of();
                    }
                })
                .orElse(List.of());

        List<EmployeeInfo> forecastEmployees = forecastWorkbook
                .map(path -> {
                    try {
                        return forecastHolidayExtractor.extractEmployeeInfos(path);
                    } catch (Exception ex) {
                        log.error("Failed to read Forecast employee infos from {}", path, ex);
                        return List.<EmployeeInfo>of();
                    }
                })
                .orElse(List.of());

        List<IsoWeek> forecastWeeks = forecastWorkbook
                .map(path -> {
                    try {
                        return forecastHolidayExtractor.extractWeekOrder(path);
                    } catch (Exception ex) {
                        log.error("Failed to read Forecast week order from {}", path, ex);
                        return List.<IsoWeek>of();
                    }
                })
                .orElse(List.of());

        List<EmployeeInfo> hrcsEmployees = hrcsHolidayExtractor.extractEmployeeInfos(hrcsFiles);

        System.out.println(asciiHolidayWeekTableFormatter.format("HRCS weekly holiday days", hrcsRecords));
        System.out.println();
        System.out.println(asciiHolidayWeekTableFormatter.format("Forecast weekly holiday days", forecastRecords));

        var results = reconciliationService.reconcile(hrcsRecords, forecastRecords);

        Path reportPath = sourceDir.resolve(properties.reportFileName());
        Path writtenReportPath = reconciliationXlsxReportWriter.write(
                reportPath,
                forecastEmployees,
                forecastWeeks,
                forecastRecords,
                hrcsEmployees,
                hrcsRecords
        );

        long matches = results.stream().filter(r -> r.status() == ReconciliationStatus.MATCH).count();
        log.info("Reconciliation run complete. HRCS files: {}, Forecast found: {}, Results: {}, Matches: {}, Report: {}",
                hrcsFiles.size(),
                forecastWorkbook.isPresent(),
                results.size(),
                matches,
                writtenReportPath);
    }
}



