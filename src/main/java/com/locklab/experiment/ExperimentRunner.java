package com.locklab.experiment;

import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

@Slf4j
public class ExperimentRunner {

    private final int warmupRounds;

    public ExperimentRunner(int warmupRounds) {
        this.warmupRounds = warmupRounds;
    }

    public ExperimentResult run(String strategy, int threadCount,
                                 Consumer<Integer> warmupTask,
                                 TaskFactory taskFactory) {
        // 워밍업
        for (int i = 0; i < warmupRounds; i++) {
            warmupTask.accept(i);
        }

        List<ThreadResult> results = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);

        for (int i = 0; i < threadCount; i++) {
            final int threadIndex = i;
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }

                long start = System.currentTimeMillis();
                try {
                    ThreadResult result = taskFactory.execute(threadIndex);
                    results.add(result);
                } catch (Exception e) {
                    long duration = System.currentTimeMillis() - start;
                    results.add(ThreadResult.failure(threadIndex, duration, 0, e.getMessage()));
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        try {
            readyLatch.await(30, TimeUnit.SECONDS);

            long totalStart = System.currentTimeMillis();
            startLatch.countDown();
            doneLatch.await(120, TimeUnit.SECONDS);
            long totalDuration = System.currentTimeMillis() - totalStart;

            executor.shutdown();
            executor.awaitTermination(10, TimeUnit.SECONDS);

            ExperimentResult result = ExperimentResult.of(strategy, threadCount, totalDuration, results);

            log.info("[{}] threads={}, duration={}ms, success={}, failure={}, deadlock={}, TPS={}",
                    strategy, threadCount, totalDuration,
                    result.successCount(), result.failureCount(), result.deadlockCount(),
                    String.format("%.2f", result.tps()));

            return result;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Experiment interrupted", e);
        }
    }

    @FunctionalInterface
    public interface TaskFactory {
        ThreadResult execute(int threadIndex);
    }
}
