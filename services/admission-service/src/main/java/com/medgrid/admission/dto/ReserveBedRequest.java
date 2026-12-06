package com.medgrid.admission.dto;

import jakarta.validation.constraints.NotBlank;

public record ReserveBedRequest(
    @NotBlank(message = "ward is required") String ward, String preferredBedNumber) {}
