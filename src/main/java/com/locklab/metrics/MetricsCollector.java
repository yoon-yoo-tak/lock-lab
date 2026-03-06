package com.locklab.metrics;

import com.locklab.experiment.ThreadResult;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class MetricsCollector {

    private final List<ThreadResult> results = new CopyOnWriteArrayList<>();

    public void record(ThreadResult result) {
        results.add(result);
    }

    public List<ThreadResult> getResults() {
        return Collections.unmodifiableList(results);
    }

    public void clear() {
        results.clear();
    }
}
