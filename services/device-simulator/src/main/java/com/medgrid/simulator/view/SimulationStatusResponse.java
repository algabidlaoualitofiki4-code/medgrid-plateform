package com.medgrid.simulator.view;

import com.medgrid.simulator.model.SimulationState;
import java.time.Instant;

public record SimulationStatusResponse(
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
