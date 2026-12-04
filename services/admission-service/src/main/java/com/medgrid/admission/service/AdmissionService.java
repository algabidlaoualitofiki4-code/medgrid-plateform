package com.medgrid.admission.service;

import com.medgrid.admission.domain.Admission;
import com.medgrid.admission.domain.Patient;
import com.medgrid.admission.dto.AdmissionCreateRequest;
import com.medgrid.admission.dto.AdmissionDTO;
import com.medgrid.admission.exception.PatientNotFoundException;
import com.medgrid.admission.repository.AdmissionRepository;
import com.medgrid.admission.repository.PatientRepository;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AdmissionService {

  private final AdmissionRepository admissionRepository;
  private final PatientRepository patientRepository;

  public AdmissionService(
      AdmissionRepository admissionRepository, PatientRepository patientRepository) {
    this.admissionRepository = admissionRepository;
    this.patientRepository = patientRepository;
  }

  public AdmissionDTO getAdmissionById(UUID id) {
    Admission admission =
        admissionRepository
            .findById(id)
            .orElseThrow(() -> new RuntimeException("Admission not found with id: " + id));
    return toDTO(admission);
  }

  public List<AdmissionDTO> getAdmissionsByPatient(UUID patientId) {
    return admissionRepository.findByPatientId(patientId).stream()
        .map(this::toDTO)
        .collect(Collectors.toList());
  }

  @Transactional
  public AdmissionDTO createAdmission(AdmissionCreateRequest request) {
    Patient patient =
        patientRepository
            .findById(request.patientId())
            .orElseThrow(() -> new PatientNotFoundException(request.patientId()));

    Admission admission = new Admission(patient, request.ward(), request.notes());
    Admission saved = admissionRepository.save(admission);
    return toDTO(saved);
  }

  private AdmissionDTO toDTO(Admission admission) {
    return new AdmissionDTO(
        admission.getId(),
        admission.getPatient().getId(),
        admission.getPatient().getFirstName(),
        admission.getPatient().getLastName(),
        admission.getStatus(),
        admission.getWard(),
        admission.getBedNumber(),
        admission.getNotes(),
        admission.getCreatedAt(),
        admission.getUpdatedAt());
  }
}
