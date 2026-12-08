package com.medgrid.telemetry.view.dto;

import jakarta.validation.constraints.NotBlank;

public record BedReservationRequest(
    @NotBlank String unitId,
    @NotBlank String admissionId,
    String patientId,
    String preferredBedId) {}
