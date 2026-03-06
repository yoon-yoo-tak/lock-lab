package com.locklab.retry;

@FunctionalInterface
public interface RetryStrategy {

    long getDelayMs(int attempt);
}
