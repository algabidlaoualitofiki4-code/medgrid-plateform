package com.medgrid.simulator.model;

import java.time.Instant;

public record SimulationSnapshot(
    SimulationState state,
    int ratePerSecond,
    int durationSeconds,
    int selectedDeviceCount,
    int connectedDeviceCount,
    long generatedCount,
    long sentCount,
    long persistedCount,
    long rejectedCount,
    long failedBatches,
    Instant startedAt,
    Instant lastBatchAt,
    String lastError) {}
