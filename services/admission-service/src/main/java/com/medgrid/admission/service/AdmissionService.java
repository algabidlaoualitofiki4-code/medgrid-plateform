package com.medgrid.admission.service;

import com.medgrid.admission.domain.Admission;
import com.medgrid.admission.domain.AdmissionStatus;
import com.medgrid.admission.domain.MutualStatus;
import com.medgrid.admission.domain.Patient;
import com.medgrid.admission.dto.AdmissionCreateRequest;
import com.medgrid.admission.dto.AdmissionDTO;
import com.medgrid.admission.dto.ConfirmAdmissionRequest;
import com.medgrid.admission.exception.PatientNotFoundException;
import com.medgrid.admission.repository.AdmissionRepository;
import com.medgrid.admission.repository.PatientRepository;
import com.medgrid.admission.soap.InsuranceCheckRequest;
import com.medgrid.admission.soap.InsuranceCheckResponse;
import com.medgrid.admission.soap.InsuranceClient;
import java.time.Instant;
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
  private final PatientMapper patientMapper;
  private final InsuranceClient insuranceClient;

  public AdmissionService(
      AdmissionRepository admissionRepository,
      PatientRepository patientRepository,
      PatientMapper patientMapper,
      InsuranceClient insuranceClient) {
    this.admissionRepository = admissionRepository;
    this.patientRepository = patientRepository;
    this.patientMapper = patientMapper;
    this.insuranceClient = insuranceClient;
  }

  public AdmissionDTO getAdmissionById(UUID id) {
    Admission a =
        admissionRepository.findById(id).orElseThrow(() -> new PatientNotFoundException(id));
    return toDTO(a);
  }

  public List<AdmissionDTO> getAdmissionsByPatient(UUID patientId) {
    return admissionRepository.findByPatientId(patientId).stream()
        .map(this::toDTO)
        .collect(Collectors.toList());
  }

  /**
   * Idempotency-aware confirmation. If the same idempotencyKey was already used on an admission,
   * return that admission (replay-safe).
   *
   * <p>Returns an AdmissionResult carrying the DTO and the HTTP status to emit: - COVERED -> ADMIS,
   * 200 - NOT_COVERED -> REJETE, 200 - PENDING -> EN_ATTENTE_MUTUELLE, 202
   */
  @Transactional
  public AdmissionResult confirmAdmission(
      UUID admissionId, ConfirmAdmissionRequest req, String idempotencyKey) {
    // 1) Idempotency replay
    if (idempotencyKey != null && !idempotencyKey.isBlank()) {
      Admission existing = admissionRepository.findByIdempotencyKey(idempotencyKey).orElse(null);
      if (existing != null) {
        return new AdmissionResult(toDTO(existing), existing.getMutualStatus());
      }
    }

    // 2) Load the admission in progress
    Admission admission =
        admissionRepository
            .findById(admissionId)
            .orElseThrow(() -> new PatientNotFoundException(admissionId));

    // 3) Stamp mutual + idempotency key
    admission.setMutualNumber(req.mutualNumber());
    admission.setMutualCode(req.mutualCode());
    if (idempotencyKey != null && !idempotencyKey.isBlank()) {
      admission.setIdempotencyKey(idempotencyKey);
    }

    // 4) Call insurance-service via SOAP (with circuit breaker + retry)
    InsuranceCheckRequest soap =
        new InsuranceCheckRequest(admissionId.toString(), req.mutualNumber(), req.mutualCode());
    InsuranceCheckResponse resp = insuranceClient.checkCoverage(soap);

    MutualStatus mutualStatus = mapStatus(resp.getStatus());
    admission.setMutualStatus(mutualStatus);
    admission.setInsuranceCheckedAt(Instant.now());
    admission.setInsuranceMessage(resp.getMessage());

    // 5) Translate into admission status
    switch (mutualStatus) {
      case COVERED -> admission.setStatus(AdmissionStatus.ADMIS);
      case NOT_COVERED -> admission.setStatus(AdmissionStatus.REJETE);
      case PENDING, UNAVAILABLE -> admission.setStatus(AdmissionStatus.EN_ATTENTE_MUTUELLE);
    }

    Admission saved = admissionRepository.save(admission);
    return new AdmissionResult(toDTO(saved), mutualStatus);
  }

  @Transactional
  public AdmissionDTO startAdmission(AdmissionCreateRequest req) {
    Patient patient =
        patientRepository
            .findById(req.patientId())
            .orElseThrow(() -> new PatientNotFoundException(req.patientId()));
    Admission admission = new Admission(patient, req.ward(), req.notes());
    admission.setStatus(AdmissionStatus.EN_COURS);
    Admission saved = admissionRepository.save(admission);
    return toDTO(saved);
  }

  private MutualStatus mapStatus(String raw) {
    if (raw == null) {
      return MutualStatus.PENDING;
    }
    return switch (raw.trim().toUpperCase()) {
      case "COVERED" -> MutualStatus.COVERED;
      case "NOT_COVERED", "REJECTED" -> MutualStatus.NOT_COVERED;
      case "UNAVAILABLE" -> MutualStatus.UNAVAILABLE;
      default -> MutualStatus.PENDING;
    };
  }

  private AdmissionDTO toDTO(Admission a) {
    return new AdmissionDTO(
        a.getId(),
        a.getPatient().getId(),
        a.getPatient().getFirstName(),
        a.getPatient().getLastName(),
        a.getStatus(),
        a.getWard(),
        a.getBedNumber(),
        a.getNotes(),
        a.getMutualNumber(),
        a.getMutualCode(),
        a.getMutualStatus(),
        a.getIdempotencyKey(),
        a.getInsuranceCheckedAt(),
        a.getInsuranceMessage(),
        a.getCreatedAt(),
        a.getUpdatedAt());
  }

  /** Carries the DTO + the mutual status so the controller can pick 200 vs 202. */
  public record AdmissionResult(AdmissionDTO dto, MutualStatus mutualStatus) {}
}
