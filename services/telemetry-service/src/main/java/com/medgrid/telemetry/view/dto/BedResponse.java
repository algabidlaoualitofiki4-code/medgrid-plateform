package com.medgrid.telemetry.view.dto;

import com.medgrid.telemetry.model.BedStatus;
import com.medgrid.telemetry.model.ClinicalSeverity;
import java.time.Instant;

public record BedResponse(
    String bedId,
    String unitId,
    BedStatus status,
    String admissionId,
    String patientId,
    Instant updatedAt,
    Long version,
    ClinicalSeverity severity) {}
