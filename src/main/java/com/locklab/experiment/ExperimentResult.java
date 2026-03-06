package com.locklab.experiment;

import java.util.List;

public record ExperimentResult(
        String strategy,
        int threadCount,
        long totalDurationMs,
        long successCount,
        long failureCount,
        long deadlockCount,
        double tps,
        double avgResponseTimeMs,
        List<ThreadResult> threadResults
) {

    public static ExperimentResult of(String strategy, int threadCount, long totalDurationMs,
                                       List<ThreadResult> threadResults) {
        long successCount = threadResults.stream().filter(ThreadResult::success).count();
        long failureCount = threadResults.stream().filter(r -> !r.success()).count();
        long deadlockCount = threadResults.stream().filter(ThreadResult::deadlocked).count();

        double tps = totalDurationMs > 0
                ? (successCount * 1000.0) / totalDurationMs
                : 0;

        double avgResponseTimeMs = threadResults.stream()
                .mapToLong(ThreadResult::durationMs)
                .average()
                .orElse(0);

        return new ExperimentResult(strategy, threadCount, totalDurationMs,
                successCount, failureCount, deadlockCount, tps, avgResponseTimeMs, threadResults);
    }
}
