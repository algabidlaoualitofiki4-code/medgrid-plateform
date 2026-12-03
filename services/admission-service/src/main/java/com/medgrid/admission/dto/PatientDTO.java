package com.medgrid.admission.dto;

import com.medgrid.admission.domain.Patient.Gender;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record PatientDTO(
    UUID id,
    String firstName,
    String lastName,
    LocalDate dateOfBirth,
    Gender gender,
    String email,
    String phone,
    String medicalRecordNumber,
    String address,
    Instant createdAt,
    Instant updatedAt) {}
