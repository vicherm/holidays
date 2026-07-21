package com.example.holidays.ingest.forecast;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class ForecastWorkbookLocator {

    public Optional<Path> locate(Path sourceDirectory, String configuredFileName) {
        Path configuredPath = sourceDirectory.resolve(configuredFileName);
        if (Files.isRegularFile(configuredPath)) {
            return Optional.of(configuredPath);
        }

        try (var paths = Files.list(sourceDirectory)) {
            return paths
                    .filter(Files::isRegularFile)
                    .filter(path -> !path.getFileName().toString().matches("ps_\\d{4}_\\d{2}\\.html"))
                    .filter(path -> path.getFileName().toString().toLowerCase().endsWith(".xls")
                            || path.getFileName().toString().toLowerCase().endsWith(".xlsx"))
                    .findFirst();
        } catch (Exception ex) {
            return Optional.empty();
        }
    }
}

