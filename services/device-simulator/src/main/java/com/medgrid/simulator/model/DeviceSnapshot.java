package com.medgrid.simulator.model;

import java.time.Instant;

public record DeviceSnapshot(
    String deviceId,
    String bedId,
    String unitId,
    String patientId,
    DeviceProfile profile,
    boolean connected,
    long generatedCount,
    long sentCount,
    Instant lastSeenAt) {}
