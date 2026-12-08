package com.medgrid.simulator.model;

import java.time.Instant;

public record VitalSample(
    String deviceId,
    String bedId,
    String patientId,
    VitalType type,
    double value,
    String unit,
    Instant measuredAt) {}
