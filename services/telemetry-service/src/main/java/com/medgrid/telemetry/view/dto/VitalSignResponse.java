package com.medgrid.telemetry.view.dto;

import com.medgrid.telemetry.model.ClinicalSeverity;
import com.medgrid.telemetry.model.VitalType;
import java.time.Instant;

public record VitalSignResponse(
    String bedId,
    String patientId,
    String unitId,
    VitalType type,
    double value,
    String unit,
    Instant measuredAt,
    ClinicalSeverity severity) {}
