package com.medgrid.telemetry.view.dto;

import com.medgrid.telemetry.model.BedStatus;
import jakarta.validation.constraints.NotNull;

public record BedStatusUpdateRequest(
    @NotNull BedStatus status, Long expectedVersion, String admissionId, String patientId) {}
