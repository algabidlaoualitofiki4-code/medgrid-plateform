package com.medgrid.telemetry.view.dto;

import com.medgrid.telemetry.model.VitalType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record VitalSignRequest(
    @NotBlank String bedId,
    String patientId,
    @NotNull VitalType type,
    double value,
    @NotBlank String unit,
    @NotNull Instant measuredAt) {}
