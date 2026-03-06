package com.locklab.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "experiment")
public class ExperimentProperties {

    private List<Integer> threadCounts = List.of(10, 50, 100, 200, 500);
    private int operationsPerThread = 1;
    private int warmupRounds = 3;
    private int initialStockQuantity = 10000;
    private int decreaseAmount = 1;
    private RetryProperties retry = new RetryProperties();
    private String resultsDir = "./results";

    @Getter
    @Setter
    public static class RetryProperties {
        private int maxRetries = 50;
        private long initialDelayMs = 1;
        private long maxDelayMs = 100;
    }
}
