package com.medgrid.admission.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record AdmissionCreateRequest(
    @NotNull(message = "Patient ID is required") UUID patientId,
    @NotBlank(message = "Ward is required") String ward,
    String notes) {}
