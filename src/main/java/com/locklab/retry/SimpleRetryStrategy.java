package com.locklab.retry;

public class SimpleRetryStrategy implements RetryStrategy {

    private final long delayMs;

    public SimpleRetryStrategy(long delayMs) {
        this.delayMs = delayMs;
    }

    @Override
    public long getDelayMs(int attempt) {
        return delayMs;
    }
}
