package com.medgrid.admission.dto;

public class ConfirmAdmissionRequest {}
import jakarta.validation.constraints.NotBlank;

public record ConfirmAdmissionRequest(
    @NotBlank(message = "mutualNumber is required") String mutualNumber,
    String mutualCode,
    String notes) {}
