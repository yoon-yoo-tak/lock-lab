package com.locklab.export;

import com.locklab.experiment.ExperimentResult;
import com.locklab.experiment.ThreadResult;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Slf4j
public class CsvExporter {

    private final Path resultsDir;

    public CsvExporter(String resultsDir) {
        this.resultsDir = Path.of(resultsDir);
    }

    public void exportSummary(String fileName, List<ExperimentResult> results) throws IOException {
        Files.createDirectories(resultsDir);
        Path filePath = resultsDir.resolve(fileName);

        List<String> lines = new ArrayList<>();
        lines.add("strategy,thread_count,total_duration_ms,success_count,failure_count,deadlock_count,tps,avg_response_time_ms");

        for (ExperimentResult result : results) {
            lines.add(String.format("%s,%d,%d,%d,%d,%d,%.2f,%.2f",
                    result.strategy(),
                    result.threadCount(),
                    result.totalDurationMs(),
                    result.successCount(),
                    result.failureCount(),
                    result.deadlockCount(),
                    result.tps(),
                    result.avgResponseTimeMs()));
        }

        Files.write(filePath, lines);
        log.info("Summary CSV exported: {}", filePath.toAbsolutePath());
    }

    public void exportDetail(String fileName, List<ExperimentResult> results) throws IOException {
        Files.createDirectories(resultsDir);
        Path filePath = resultsDir.resolve(fileName);

        List<String> lines = new ArrayList<>();
        lines.add("strategy,thread_count,thread_index,success,duration_ms,retry_count,deadlocked,error");

        for (ExperimentResult result : results) {
            for (ThreadResult tr : result.threadResults()) {
                lines.add(String.format("%s,%d,%d,%b,%d,%d,%b,%s",
                        result.strategy(),
                        result.threadCount(),
                        tr.threadIndex(),
                        tr.success(),
                        tr.durationMs(),
                        tr.retryCount(),
                        tr.deadlocked(),
                        tr.error() != null ? "\"" + tr.error().replace("\"", "\"\"") + "\"" : ""));
            }
        }

        Files.write(filePath, lines);
        log.info("Detail CSV exported: {}", filePath.toAbsolutePath());
    }
}
