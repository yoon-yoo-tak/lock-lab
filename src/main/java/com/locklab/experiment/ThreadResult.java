package com.locklab.experiment;

public record ThreadResult(
        int threadIndex,
        boolean success,
        long durationMs,
        int retryCount,
        boolean deadlocked,
        String error
) {

    public static ThreadResult success(int threadIndex, long durationMs, int retryCount) {
        return new ThreadResult(threadIndex, true, durationMs, retryCount, false, null);
    }

    public static ThreadResult failure(int threadIndex, long durationMs, int retryCount, String error) {
        return new ThreadResult(threadIndex, false, durationMs, retryCount, false, error);
    }

    public static ThreadResult deadlock(int threadIndex, long durationMs, int retryCount) {
        return new ThreadResult(threadIndex, false, durationMs, retryCount, true, "Deadlock");
    }
}
