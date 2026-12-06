package com.medgrid.admission.dto;

import java.time.LocalDate;

public record PatientSearchRequest(
    String firstName, String lastName, LocalDate dateOfBirth, String medicalRecordNumber) {}
