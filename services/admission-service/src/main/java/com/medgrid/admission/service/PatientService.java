package com.medgrid.admission.service;

import com.medgrid.admission.domain.Patient;
import com.medgrid.admission.dto.PatientDTO;
import com.medgrid.admission.exception.DuplicatePatientException;
import com.medgrid.admission.exception.PatientNotFoundException;
import com.medgrid.admission.repository.PatientRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PatientService {

  private final PatientRepository patientRepository;
  private final PatientMapper patientMapper;

  public PatientService(PatientRepository patientRepository, PatientMapper patientMapper) {
    this.patientRepository = patientRepository;
    this.patientMapper = patientMapper;
  }

  public PatientDTO getPatientById(UUID id) {
    Patient patient =
        patientRepository.findById(id).orElseThrow(() -> new PatientNotFoundException(id));
    return patientMapper.toDTO(patient);
  }

  public PatientDTO getPatientByMRN(String medicalRecordNumber) {
    Patient patient =
        patientRepository
            .findByMedicalRecordNumber(medicalRecordNumber)
            .orElseThrow(() -> new PatientNotFoundException(medicalRecordNumber));
    return patientMapper.toDTO(patient);
  }

  public List<PatientDTO> searchPatients(String lastName, LocalDate dateOfBirth) {
    List<Patient> patients;

    if (lastName != null && dateOfBirth != null) {
      patients = patientRepository.findByLastNameIgnoreCaseAndDateOfBirth(lastName, dateOfBirth);
    } else if (lastName != null) {
      patients = patientRepository.findByLastNameContainingIgnoreCase(lastName);
    } else {
      throw new IllegalArgumentException("At least one search criteria must be provided");
    }

    return patients.stream().map(patientMapper::toDTO).collect(Collectors.toList());
  }

  @Transactional
  public PatientDTO createPatient(PatientDTO patientDTO) {
    if (patientRepository.existsByMedicalRecordNumber(patientDTO.medicalRecordNumber())) {
      throw new DuplicatePatientException(patientDTO.medicalRecordNumber());
    }

    Patient patient = patientMapper.toEntity(patientDTO);
    Patient saved = patientRepository.save(patient);
    return patientMapper.toDTO(saved);
  }
}
