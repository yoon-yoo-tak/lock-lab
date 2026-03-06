package com.locklab.experiment;

import com.locklab.config.ExperimentProperties;
import com.locklab.config.MySqlTestContainersConfig;
import com.locklab.domain.stock.Stock;
import com.locklab.export.CsvExporter;
import com.locklab.metrics.MetricsAggregator;
import com.locklab.repository.stock.StockJpaRepository;
import com.locklab.retry.ExponentialBackoffJitterRetryStrategy;
import com.locklab.retry.ExponentialBackoffRetryStrategy;
import com.locklab.retry.RetryStrategy;
import com.locklab.retry.SimpleRetryStrategy;
import com.locklab.service.stock.OptimisticLockStockService;
import com.locklab.support.DatabaseCleanUp;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@Slf4j
@SpringBootTest
@Import(MySqlTestContainersConfig.class)
class RetryStrategyExperimentTest {

    @Autowired
    private OptimisticLockStockService optimisticLockStockService;

    @Autowired
    private StockJpaRepository stockJpaRepository;

    @Autowired
    private ExperimentProperties properties;

    @Autowired
    private DatabaseCleanUp databaseCleanUp;

    @AfterEach
    void cleanUp() {
        databaseCleanUp.execute();
    }

    @Test
    void compare_retry_strategies() throws Exception {
        ExperimentProperties.RetryProperties retryProps = properties.getRetry();

        Map<String, RetryStrategy> strategies = new LinkedHashMap<>();
        strategies.put("SIMPLE_RETRY", new SimpleRetryStrategy(retryProps.getInitialDelayMs()));
        strategies.put("EXPONENTIAL_BACKOFF", new ExponentialBackoffRetryStrategy(
                retryProps.getInitialDelayMs(), retryProps.getMaxDelayMs()));
        strategies.put("EXPONENTIAL_BACKOFF_JITTER", new ExponentialBackoffJitterRetryStrategy(
                retryProps.getInitialDelayMs(), retryProps.getMaxDelayMs()));

        List<ExperimentResult> allResults = new ArrayList<>();
        ExperimentRunner runner = new ExperimentRunner(properties.getWarmupRounds());

        for (int threadCount : properties.getThreadCounts()) {
            for (Map.Entry<String, RetryStrategy> entry : strategies.entrySet()) {
                allResults.add(runWithRetryStrategy(runner, entry.getKey(), entry.getValue(),
                        threadCount, retryProps.getMaxRetries()));
                databaseCleanUp.execute();
            }
        }

        // CSV 출력
        CsvExporter exporter = new CsvExporter(properties.getResultsDir());
        exporter.exportSummary("experiment2_summary.csv", allResults);
        exporter.exportDetail("experiment2_detail.csv", allResults);

        // 결과 로그 출력
        allResults.forEach(r -> log.info("\n{}", MetricsAggregator.summarize(r)));

        assertThat(allResults).isNotEmpty();
    }

    private ExperimentResult runWithRetryStrategy(ExperimentRunner runner, String strategyName,
                                                   RetryStrategy retryStrategy, int threadCount,
                                                   int maxRetries) {
        int initialQuantity = threadCount + properties.getWarmupRounds() + 100;
        Stock stock = stockJpaRepository.save(new Stock("retry-product", initialQuantity));

        return runner.run(strategyName, threadCount,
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
                                long delay = retryStrategy.getDelayMs(retryCount);
                                Thread.sleep(delay);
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
}
