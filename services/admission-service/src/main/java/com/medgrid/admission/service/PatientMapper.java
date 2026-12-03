package com.medgrid.admission.service;

import com.medgrid.admission.domain.Patient;
import com.medgrid.admission.dto.PatientDTO;
import org.springframework.stereotype.Component;

@Component
public class PatientMapper {

  public PatientDTO toDTO(Patient patient) {
    return new PatientDTO(
        patient.getId(),
        patient.getFirstName(),
        patient.getLastName(),
        patient.getDateOfBirth(),
        patient.getGender(),
        patient.getEmail(),
        patient.getPhone(),
        patient.getMedicalRecordNumber(),
        patient.getAddress(),
        patient.getCreatedAt(),
        patient.getUpdatedAt());
  }

  public Patient toEntity(PatientDTO dto) {
    Patient patient = new Patient();
    patient.setId(dto.id());
    patient.setFirstName(dto.firstName());
    patient.setLastName(dto.lastName());
    patient.setDateOfBirth(dto.dateOfBirth());
    patient.setGender(dto.gender());
    patient.setEmail(dto.email());
    patient.setPhone(dto.phone());
    patient.setMedicalRecordNumber(dto.medicalRecordNumber());
    patient.setAddress(dto.address());
    return patient;
  }
}
