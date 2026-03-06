package com.locklab.retry;

public class ExponentialBackoffRetryStrategy implements RetryStrategy {

    private final long initialDelayMs;
    private final long maxDelayMs;

    public ExponentialBackoffRetryStrategy(long initialDelayMs, long maxDelayMs) {
        this.initialDelayMs = initialDelayMs;
        this.maxDelayMs = maxDelayMs;
    }

    @Override
    public long getDelayMs(int attempt) {
        long delay = initialDelayMs * (1L << attempt);
        return Math.min(delay, maxDelayMs);
    }
}
