package com.medgrid.admission.service;

import com.medgrid.admission.domain.Admission;
import com.medgrid.admission.domain.AdmissionStatus;
import com.medgrid.admission.domain.Patient;
import com.medgrid.admission.dto.AdmissionCreateRequest;
import com.medgrid.admission.dto.AdmissionDTO;
import com.medgrid.admission.dto.ReserveBedRequest;
import com.medgrid.admission.exception.PatientNotFoundException;
import com.medgrid.admission.grpc.ReserveBedResponse;
import com.medgrid.admission.grpc.TelemetryGrpcClient;
import com.medgrid.admission.repository.AdmissionRepository;
import com.medgrid.admission.repository.PatientRepository;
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
  private final TelemetryGrpcClient telemetryClient;

  public AdmissionService(
      AdmissionRepository admissionRepository,
      PatientRepository patientRepository,
      PatientMapper patientMapper,
      TelemetryGrpcClient telemetryClient) {
    this.admissionRepository = admissionRepository;
    this.patientRepository = patientRepository;
    this.patientMapper = patientMapper;
    this.telemetryClient = telemetryClient;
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

  /**
   * Saga step 2: atomically reserve a bed via telemetry-service gRPC.
   *
   * <p>- success (reserved=true) -> status LIT_RESERVE, 200 - degraded (degraded=true) -> status
   * EN_ATTENTE_LIT, 202 - refused (reserved=false) -> status REJETE, 200 (no bed available)
   */
  @Transactional
  public ReserveBedResult reserveBed(UUID admissionId, ReserveBedRequest req) {
    Admission admission =
        admissionRepository
            .findById(admissionId)
            .orElseThrow(() -> new PatientNotFoundException(admissionId));

    ReserveBedResponse resp = telemetryClient.reserveBed(admissionId.toString(), req.ward());

    if (resp.getReserved()) {
      admission.setStatus(AdmissionStatus.LIT_RESERVE);
      admission.setBedNumber(resp.getBedNumber());
      admission.setBedReservedAt(Instant.now());
    } else if (resp.getDegraded()) {
      admission.setStatus(AdmissionStatus.EN_ATTENTE_LIT);
      admission.setBedNumber(null);
    } else {
      admission.setStatus(AdmissionStatus.REJETE);
      admission.setBedNumber(null);
    }
    admission.setNotes(resp.getMessage());

    Admission saved = admissionRepository.save(admission);
    return new ReserveBedResult(toDTO(saved), resp.getReserved(), resp.getDegraded());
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
        a.getBedReservedAt(),
        false,
        a.getNotes(),
        a.getCreatedAt(),
        a.getUpdatedAt());
  }

  public record ReserveBedResult(AdmissionDTO dto, boolean reserved, boolean degraded) {}
}
