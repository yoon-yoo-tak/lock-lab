package com.locklab.retry;

import java.util.concurrent.ThreadLocalRandom;

public class ExponentialBackoffJitterRetryStrategy implements RetryStrategy {

    private final long initialDelayMs;
    private final long maxDelayMs;

    public ExponentialBackoffJitterRetryStrategy(long initialDelayMs, long maxDelayMs) {
        this.initialDelayMs = initialDelayMs;
        this.maxDelayMs = maxDelayMs;
    }

    @Override
    public long getDelayMs(int attempt) {
        long delay = initialDelayMs * (1L << attempt);
        delay = Math.min(delay, maxDelayMs);
        return ThreadLocalRandom.current().nextLong(1, delay + 1);
    }
}
