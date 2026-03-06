package com.locklab.experiment;

import com.locklab.config.ExperimentProperties;
import com.locklab.config.MySqlTestContainersConfig;
import com.locklab.domain.stock.Stock;
import com.locklab.export.CsvExporter;
import com.locklab.metrics.MetricsAggregator;
import com.locklab.repository.stock.StockAtomicRepository;
import com.locklab.repository.stock.StockJpaRepository;
import com.locklab.service.stock.AtomicUpdateStockService;
import com.locklab.service.stock.OptimisticLockStockService;
import com.locklab.service.stock.PessimisticLockStockService;
import com.locklab.support.DatabaseCleanUp;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Slf4j
@SpringBootTest
@Import(MySqlTestContainersConfig.class)
class LockStrategyExperimentTest {

    @Autowired
    private PessimisticLockStockService pessimisticLockStockService;

    @Autowired
    private OptimisticLockStockService optimisticLockStockService;

    @Autowired
    private AtomicUpdateStockService atomicUpdateStockService;

    @Autowired
    private StockJpaRepository stockJpaRepository;

    @Autowired
    private StockAtomicRepository stockAtomicRepository;

    @Autowired
    private ExperimentProperties properties;

    @Autowired
    private DatabaseCleanUp databaseCleanUp;

    @AfterEach
    void cleanUp() {
        databaseCleanUp.execute();
    }

    @Test
    void pessimistic_vs_optimistic_vs_atomic() throws Exception {
        List<ExperimentResult> allResults = new ArrayList<>();
        ExperimentRunner runner = new ExperimentRunner(properties.getWarmupRounds());

        for (int threadCount : properties.getThreadCounts()) {
            // Pessimistic Lock
            allResults.add(runPessimistic(runner, threadCount));
            databaseCleanUp.execute();

            // Optimistic Lock (with simple retry)
            allResults.add(runOptimistic(runner, threadCount));
            databaseCleanUp.execute();

            // Atomic Update
            allResults.add(runAtomic(runner, threadCount));
            databaseCleanUp.execute();
        }

        // CSV 출력
        CsvExporter exporter = new CsvExporter(properties.getResultsDir());
        exporter.exportSummary("experiment1_summary.csv", allResults);
        exporter.exportDetail("experiment1_detail.csv", allResults);

        // 결과 로그 출력
        allResults.forEach(r -> log.info("\n{}", MetricsAggregator.summarize(r)));

        assertThat(allResults).isNotEmpty();
    }

    private ExperimentResult runPessimistic(ExperimentRunner runner, int threadCount) {
        int initialQuantity = threadCount + properties.getWarmupRounds() + 100;
        Stock stock = stockJpaRepository.save(new Stock("pessimistic-product", initialQuantity));

        return runner.run("PESSIMISTIC", threadCount,
                i -> pessimisticLockStockService.decrease(stock.getId(), properties.getDecreaseAmount()),
                threadIndex -> {
                    long start = System.currentTimeMillis();
                    try {
                        pessimisticLockStockService.decrease(stock.getId(), properties.getDecreaseAmount());
                        return ThreadResult.success(threadIndex, System.currentTimeMillis() - start, 0);
                    } catch (Exception e) {
                        long duration = System.currentTimeMillis() - start;
                        if (isDeadlock(e)) {
                            return ThreadResult.deadlock(threadIndex, duration, 0);
                        }
                        return ThreadResult.failure(threadIndex, duration, 0, e.getMessage());
                    }
                });
    }

    private ExperimentResult runOptimistic(ExperimentRunner runner, int threadCount) {
        int maxRetries = properties.getRetry().getMaxRetries();
        int initialQuantity = threadCount + properties.getWarmupRounds() + 100;
        Stock stock = stockJpaRepository.save(new Stock("optimistic-product", initialQuantity));

        return runner.run("OPTIMISTIC", threadCount,
                i -> {
                    try {
                        optimisticLockStockService.decrease(stock.getId(), properties.getDecreaseAmount());
                    } catch (ObjectOptimisticLockingFailureException ignored) {
                    }
                },
                threadIndex -> {
                    long start = System.currentTimeMillis();
                    int retryCount = 0;
                    while (retryCount <= maxRetries) {
                        try {
                            optimisticLockStockService.decrease(stock.getId(), properties.getDecreaseAmount());
                            return ThreadResult.success(threadIndex, System.currentTimeMillis() - start, retryCount);
                        } catch (ObjectOptimisticLockingFailureException e) {
                            retryCount++;
                            if (retryCount > maxRetries) {
                                return ThreadResult.failure(threadIndex, System.currentTimeMillis() - start,
                                        retryCount, "Max retries exceeded");
                            }
                            try {
                                Thread.sleep(1);
                            } catch (InterruptedException ie) {
                                Thread.currentThread().interrupt();
                                return ThreadResult.failure(threadIndex, System.currentTimeMillis() - start,
                                        retryCount, "Interrupted");
                            }
                        } catch (Exception e) {
                            return ThreadResult.failure(threadIndex, System.currentTimeMillis() - start,
                                    retryCount, e.getMessage());
                        }
                    }
                    return ThreadResult.failure(threadIndex, System.currentTimeMillis() - start,
                            retryCount, "Max retries exceeded");
                });
    }

    private ExperimentResult runAtomic(ExperimentRunner runner, int threadCount) {
        int initialQuantity = threadCount + properties.getWarmupRounds() + 100;
        Stock stock = stockAtomicRepository.save(new Stock("atomic-product", initialQuantity));

        return runner.run("ATOMIC", threadCount,
                i -> atomicUpdateStockService.decrease(stock.getId(), properties.getDecreaseAmount()),
                threadIndex -> {
                    long start = System.currentTimeMillis();
                    try {
                        boolean result = atomicUpdateStockService.decrease(stock.getId(), properties.getDecreaseAmount());
                        if (result) {
                            return ThreadResult.success(threadIndex, System.currentTimeMillis() - start, 0);
                        } else {
                            return ThreadResult.failure(threadIndex, System.currentTimeMillis() - start, 0,
                                    "Insufficient stock");
                        }
                    } catch (Exception e) {
                        long duration = System.currentTimeMillis() - start;
                        if (isDeadlock(e)) {
                            return ThreadResult.deadlock(threadIndex, duration, 0);
                        }
                        return ThreadResult.failure(threadIndex, duration, 0, e.getMessage());
                    }
                });
    }

    private boolean isDeadlock(Exception e) {
        String message = e.getMessage();
        return message != null && message.toLowerCase().contains("deadlock");
    }
}
