package com.medgrid.billing.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AdmissionClosedEvent(
        UUID eventId,
        UUID admissionId,
        UUID patientId,
        String insuredNumber,
        String claimNumber,
        Instant closedAt,
        List<Line> lines) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Line(String actCode, String label, int quantity) {}
}