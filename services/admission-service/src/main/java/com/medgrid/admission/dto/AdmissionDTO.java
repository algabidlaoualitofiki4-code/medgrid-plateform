package com.medgrid.admission.dto;

import com.medgrid.admission.domain.AdmissionStatus;
import com.medgrid.admission.domain.MutualStatus;
import java.time.Instant;
import java.util.UUID;

public record AdmissionDTO(
        UUID id,
        UUID patientId,
        String patientFirstName,
        String patientLastName,
        AdmissionStatus status,
        String ward,
        String bedNumber,
        Instant bedReservedAt,
        boolean degraded,
        String notes,
        String mutualNumber,
        String mutualCode,
        MutualStatus mutualStatus,
        String idempotencyKey,
        Instant insuranceCheckedAt,
        String insuranceMessage,
        Instant createdAt,
        Instant updatedAt) {}