package com.locklab.metrics;

import com.locklab.experiment.ExperimentResult;
import com.locklab.experiment.ThreadResult;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class MetricsAggregator {

    public static String summarize(ExperimentResult result) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("=== %s (threads=%d) ===%n", result.strategy(), result.threadCount()));
        sb.append(String.format("Total Duration: %d ms%n", result.totalDurationMs()));
        sb.append(String.format("Success: %d, Failure: %d, Deadlock: %d%n",
                result.successCount(), result.failureCount(), result.deadlockCount()));
        sb.append(String.format("TPS: %.2f%n", result.tps()));
        sb.append(String.format("Avg Response Time: %.2f ms%n", result.avgResponseTimeMs()));

        // Starvation 분석
        Map<Boolean, List<ThreadResult>> partitioned = result.threadResults().stream()
                .collect(Collectors.partitioningBy(ThreadResult::success));

        List<ThreadResult> failures = partitioned.get(false);
        if (!failures.isEmpty()) {
            long highRetryCount = failures.stream()
                    .filter(r -> r.retryCount() >= 5)
                    .count();
            sb.append(String.format("High-retry failures (>=5 retries): %d%n", highRetryCount));
        }

        return sb.toString();
    }

    public static double calculateP99(List<ThreadResult> results) {
        List<Long> sorted = results.stream()
                .mapToLong(ThreadResult::durationMs)
                .sorted()
                .boxed()
                .toList();

        if (sorted.isEmpty()) return 0;

        int index = (int) Math.ceil(sorted.size() * 0.99) - 1;
        return sorted.get(Math.max(0, index));
    }
}
