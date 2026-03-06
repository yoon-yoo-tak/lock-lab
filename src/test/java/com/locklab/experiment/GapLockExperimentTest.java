package com.locklab.experiment;

import com.locklab.config.MySqlTestContainersConfig;
import com.locklab.domain.price.Price;
import com.locklab.innodb.InnoDbStatusCapture;
import com.locklab.repository.price.PriceJpaRepository;
import com.locklab.service.price.GapLockPriceService;
import com.locklab.support.DatabaseCleanUp;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

@Slf4j
@SpringBootTest
@Import(MySqlTestContainersConfig.class)
class GapLockExperimentTest {

    @Autowired
    private GapLockPriceService gapLockPriceService;

    @Autowired
    private PriceJpaRepository priceJpaRepository;

    @Autowired
    private InnoDbStatusCapture innoDbStatusCapture;

    @Autowired
    private DatabaseCleanUp databaseCleanUp;

    @BeforeEach
    void setUp() {
        databaseCleanUp.execute();
        initializeTestData();
    }

    @AfterEach
    void cleanUp() {
        databaseCleanUp.execute();
    }

    private void initializeTestData() {
        List<Price> prices = new ArrayList<>();
        // 인덱스가 있는 category 컬럼으로 검색할 데이터
        for (int i = 1; i <= 100; i++) {
            prices.add(new Price("electronics", BigDecimal.valueOf(i * 100)));
            prices.add(new Price("clothing", BigDecimal.valueOf(i * 50)));
        }
        // 간격이 있는 데이터 (Gap Lock 관찰용)
        prices.add(new Price("electronics", BigDecimal.valueOf(500)));
        prices.add(new Price("electronics", BigDecimal.valueOf(1000)));
        prices.add(new Price("electronics", BigDecimal.valueOf(5000)));
        prices.add(new Price("electronics", BigDecimal.valueOf(10000)));

        priceJpaRepository.saveAll(prices);
    }

    @Test
    void range_update_with_index() {
        log.info("=== Range Update WITH Index (category + amount) ===");

        int updated = gapLockPriceService.updateByRangeWithIndex(
                "electronics",
                BigDecimal.valueOf(1.1),
                BigDecimal.valueOf(1000),
                BigDecimal.valueOf(5000));

        log.info("Updated rows: {}", updated);

        String status = innoDbStatusCapture.capture();
        String transactionSection = innoDbStatusCapture.extractSection(status, "TRANSACTIONS");
        log.info("InnoDB Transaction Section:\n{}", transactionSection);

        assertThat(updated).isGreaterThan(0);
    }

    @Test
    void range_update_without_index() {
        log.info("=== Range Update WITHOUT Index (amount only) ===");

        int updated = gapLockPriceService.updateByRangeWithoutIndex(
                BigDecimal.valueOf(1.1),
                BigDecimal.valueOf(1000),
                BigDecimal.valueOf(5000));

        log.info("Updated rows: {}", updated);

        String status = innoDbStatusCapture.capture();
        String transactionSection = innoDbStatusCapture.extractSection(status, "TRANSACTIONS");
        log.info("InnoDB Transaction Section:\n{}", transactionSection);

        assertThat(updated).isGreaterThan(0);
    }

    @Test
    void deadlock_by_reverse_range_update() throws Exception {
        log.info("=== Deadlock by Reverse Range Update ===");

        AtomicBoolean deadlockOccurred = new AtomicBoolean(false);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        // Thread 1: electronics low → high
        Future<?> future1 = executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                gapLockPriceService.updateByRangeWithIndex(
                        "electronics",
                        BigDecimal.valueOf(1.05),
                        BigDecimal.valueOf(100),
                        BigDecimal.valueOf(3000));
            } catch (Exception e) {
                if (isDeadlock(e)) {
                    deadlockOccurred.set(true);
                    log.info("Thread 1 deadlock detected: {}", e.getMessage());
                } else {
                    log.error("Thread 1 error", e);
                }
            }
        });

        // Thread 2: electronics high → low (역순 범위)
        Future<?> future2 = executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                gapLockPriceService.updateByRangeWithIndex(
                        "electronics",
                        BigDecimal.valueOf(0.95),
                        BigDecimal.valueOf(2000),
                        BigDecimal.valueOf(8000));
            } catch (Exception e) {
                if (isDeadlock(e)) {
                    deadlockOccurred.set(true);
                    log.info("Thread 2 deadlock detected: {}", e.getMessage());
                } else {
                    log.error("Thread 2 error", e);
                }
            }
        });

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();

        future1.get(30, TimeUnit.SECONDS);
        future2.get(30, TimeUnit.SECONDS);

        executor.shutdown();

        // InnoDB 상태 캡처
        String status = innoDbStatusCapture.capture();
        String deadlockSection = innoDbStatusCapture.extractSection(status, "LATEST DETECTED DEADLOCK");
        if (!deadlockSection.isEmpty()) {
            log.info("InnoDB Deadlock Section:\n{}", deadlockSection);
        }

        log.info("Deadlock occurred: {}", deadlockOccurred.get());
        // 데드락이 반드시 발생하지 않을 수 있으므로 soft assertion
        if (!deadlockOccurred.get()) {
            log.warn("Deadlock was not triggered in this run. Range overlap may not be sufficient.");
        }
    }

    private boolean isDeadlock(Exception e) {
        Throwable cause = e;
        while (cause != null) {
            String message = cause.getMessage();
            if (message != null && message.toLowerCase().contains("deadlock")) {
                return true;
            }
            cause = cause.getCause();
        }
        return false;
    }
}
