package com.example.holidays.ingest.hrcs;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class HrcsWorkbookScanner {

    private static final Pattern HRCS_FILE_PATTERN = Pattern.compile("ps_\\d{4}_\\d{2}\\.html", Pattern.CASE_INSENSITIVE);

    public List<Path> listHrcsFiles(Path sourceDirectory) throws IOException {
        if (!Files.isDirectory(sourceDirectory)) {
            return List.of();
        }

        try (var paths = Files.list(sourceDirectory)) {
            return paths
                    .filter(Files::isRegularFile)
                    .filter(path -> HRCS_FILE_PATTERN.matcher(path.getFileName().toString()).matches())
                    .sorted(Comparator.naturalOrder())
                    .toList();
        }
    }
}

