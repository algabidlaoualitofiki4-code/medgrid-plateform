package com.medgrid.simulator.view;

import com.medgrid.simulator.model.DeviceProfile;
import java.time.Instant;

public record DeviceSummaryResponse(
    String deviceId,
    String bedId,
    String unitId,
    String patientId,
    DeviceProfile profile,
    boolean connected,
    long generatedCount,
    long sentCount,
    Instant lastSeenAt) {}
