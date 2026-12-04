package com.medgrid.admission.dto;

import com.medgrid.admission.domain.AdmissionStatus;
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
    String notes,
    Instant createdAt,
    Instant updatedAt) {}
