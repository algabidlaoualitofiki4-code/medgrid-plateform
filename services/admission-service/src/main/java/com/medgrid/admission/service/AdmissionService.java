package com.medgrid.admission.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medgrid.admission.domain.Admission;
import com.medgrid.admission.domain.AdmissionStatus;
import com.medgrid.admission.domain.MutualStatus;
import com.medgrid.admission.domain.Patient;
import com.medgrid.admission.dto.AdmissionCreateRequest;
import com.medgrid.admission.dto.AdmissionDTO;
import com.medgrid.admission.dto.CloseAdmissionRequest;
import com.medgrid.admission.dto.ConfirmAdmissionRequest;
import com.medgrid.admission.dto.ReserveBedRequest;
import com.medgrid.admission.exception.PatientNotFoundException;
import com.medgrid.admission.grpc.ReleaseBedResponse;
import com.medgrid.admission.grpc.ReserveBedResponse;
import com.medgrid.admission.grpc.TelemetryGrpcClient;
import com.medgrid.admission.outbox.AdmissionEventType;
import com.medgrid.admission.outbox.OutboxEvent;
import com.medgrid.admission.outbox.OutboxEventRepository;
import com.medgrid.admission.outbox.OutboxPublisher;
import com.medgrid.admission.repository.AdmissionRepository;
import com.medgrid.admission.repository.PatientRepository;
import com.medgrid.admission.soap.InsuranceClient;
import com.medgrid.insurance.v1.RequestPreApprovalRequest;
import com.medgrid.insurance.v1.RequestPreApprovalResponse;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
  private final OutboxEventRepository outboxRepository;
  private final OutboxPublisher outboxPublisher;
  private final InsuranceClient insuranceClient;
  private final ObjectMapper objectMapper; // <-- Ajouté pour sérialiser le JSON

  public AdmissionService(
          AdmissionRepository admissionRepository,
          PatientRepository patientRepository,
          PatientMapper patientMapper,
          TelemetryGrpcClient telemetryClient,
          OutboxEventRepository outboxRepository,
          OutboxPublisher outboxPublisher,
          InsuranceClient insuranceClient,
          ObjectMapper objectMapper) { // <-- Ajouté
    this.admissionRepository = admissionRepository;
    this.patientRepository = patientRepository;
    this.patientMapper = patientMapper;
    this.telemetryClient = telemetryClient;
    this.outboxRepository = outboxRepository;
    this.outboxPublisher = outboxPublisher;
    this.insuranceClient = insuranceClient;
    this.objectMapper = objectMapper;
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
    saveOutbox(saved, AdmissionEventType.ADMISSION_STARTED);
    return toDTO(saved);
  }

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
      Admission saved = admissionRepository.save(admission);
      saveOutbox(saved, AdmissionEventType.BED_RESERVED);
      return new ReserveBedResult(toDTO(saved), true, false);
    } else if (resp.getDegraded()) {
      admission.setStatus(AdmissionStatus.EN_ATTENTE_LIT);
      admission.setBedNumber(null);
      Admission saved = admissionRepository.save(admission);
      return new ReserveBedResult(toDTO(saved), false, true);
    } else {
      admission.setStatus(AdmissionStatus.REJETE);
      admission.setBedNumber(null);
      Admission saved = admissionRepository.save(admission);
      saveOutbox(saved, AdmissionEventType.ADMISSION_REJECTED);
      return new ReserveBedResult(toDTO(saved), false, false);
    }
  }

  @Transactional
  public AdmissionResult confirmAdmission(
          UUID admissionId, ConfirmAdmissionRequest req, String idempotencyKey) {
    if (idempotencyKey != null && !idempotencyKey.isBlank()) {
      Admission existing = admissionRepository.findByIdempotencyKey(idempotencyKey).orElse(null);
      if (existing != null) {
        return new AdmissionResult(toDTO(existing), existing.getMutualStatus());
      }
    }

    Admission admission =
            admissionRepository
                    .findById(admissionId)
                    .orElseThrow(() -> new PatientNotFoundException(admissionId));

    admission.setMutualNumber(req.mutualNumber());
    admission.setMutualCode(req.mutualCode());
    if (idempotencyKey != null && !idempotencyKey.isBlank()) {
      admission.setIdempotencyKey(idempotencyKey);
    }

    // Appel SOAP réel (RequestPreApproval)
    RequestPreApprovalRequest soapReq = new RequestPreApprovalRequest();
    soapReq.setInsuredNumber(req.mutualNumber());
    soapReq.setActCode("ADMISSION");
    soapReq.setEstimatedAmount(BigDecimal.ZERO);

    RequestPreApprovalResponse resp = insuranceClient.requestPreApproval(soapReq);

    admission.setClaimNumber(resp.getClaimNumber());
    admission.setInsuranceCheckedAt(Instant.now());

    MutualStatus mutualStatus = (resp.getClaimNumber() != null) ? MutualStatus.COVERED : MutualStatus.NOT_COVERED;
    admission.setMutualStatus(mutualStatus);
    admission.setInsuranceMessage("Pre-approval OK. Covered amount: " + resp.getCoveredAmount());

    switch (mutualStatus) {
      case COVERED -> {
        admission.setStatus(AdmissionStatus.ADMIS);
        Admission saved = admissionRepository.save(admission);
        saveOutbox(saved, AdmissionEventType.ADMISSION_CONFIRMED);
        return new AdmissionResult(toDTO(saved), mutualStatus);
      }
      case NOT_COVERED -> {
        admission.setStatus(AdmissionStatus.REJETE);
        compensateBedRelease(admission, "ADMISSION_REJECTED");
        Admission saved = admissionRepository.save(admission);
        saveOutbox(saved, AdmissionEventType.ADMISSION_REJECTED);
        return new AdmissionResult(toDTO(saved), mutualStatus);
      }
      case PENDING, UNAVAILABLE -> {
        admission.setStatus(AdmissionStatus.EN_ATTENTE_MUTUELLE);
        Admission saved = admissionRepository.save(admission);
        saveOutbox(saved, AdmissionEventType.ADMISSION_PENDING_INSURANCE);
        return new AdmissionResult(toDTO(saved), mutualStatus);
      }
      default -> throw new IllegalStateException("Unknown mutual status: " + mutualStatus);
    }
  }

  // =========================================================================
  // NOUVELLE MÉTHODE : CLÔTURE DE L'ADMISSION
  // =========================================================================
  @Transactional
  public AdmissionDTO closeAdmission(UUID admissionId, CloseAdmissionRequest req) {
    Admission admission =
            admissionRepository
                    .findById(admissionId)
                    .orElseThrow(() -> new PatientNotFoundException(admissionId));

    // Si déjà clôturée, on ne fait rien
    if (admission.getStatus() == AdmissionStatus.CLOTUREE) {
      return toDTO(admission);
    }

    admission.setStatus(AdmissionStatus.CLOTUREE);
    admission.setClosedAt(Instant.now());
    Admission saved = admissionRepository.save(admission);

    // Préparation du JSON pour Billing-Service (Option B)
    Map<String, Object> payloadMap = new HashMap<>();
    payloadMap.put("admissionId", saved.getId());
    payloadMap.put("patientId", saved.getPatient().getId());
    payloadMap.put("ward", saved.getWard());
    payloadMap.put("admittedAt", saved.getCreatedAt());
    payloadMap.put("closedAt", saved.getClosedAt());
    payloadMap.put("acts", req.acts());

    try {
      String payloadJson = objectMapper.writeValueAsString(payloadMap);
      outboxRepository.save(new OutboxEvent(saved.getId(), "Admission", AdmissionEventType.ADMISSION_CLOTUREE, payloadJson));
    } catch (Exception e) {
      throw new RuntimeException("Failed to serialize outbox payload", e);
    }

    return toDTO(saved);
  }
  // =========================================================================

  private void compensateBedRelease(Admission admission, String reason) {
    if (admission.getBedNumber() == null || admission.getBedNumber().isBlank()) {
      return;
    }
    ReleaseBedResponse resp =
            telemetryClient.releaseBed(admission.getId().toString(), admission.getBedNumber(), reason);
    logRelease(resp, admission.getId());
    admission.setBedNumber(null);
    admission.setBedReservedAt(null);
    saveOutbox(admission, AdmissionEventType.BED_RELEASED);
  }

  private void logRelease(ReleaseBedResponse resp, UUID admissionId) {
    if (resp.getDegraded()) {
      // Outbox event already written; reconciliation will retry.
    }
  }

  private void saveOutbox(Admission admission, String eventType) {
    String payload = outboxPublisher.toJson(admission, eventType);
    outboxRepository.save(new OutboxEvent(admission.getId(), "Admission", eventType, payload));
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
            a.getMutualNumber(),
            a.getMutualCode(),
            a.getMutualStatus(),
            a.getIdempotencyKey(),
            a.getInsuranceCheckedAt(),
            a.getInsuranceMessage(),
            a.getCreatedAt(),
            a.getUpdatedAt());
  }

  public record ReserveBedResult(AdmissionDTO dto, boolean reserved, boolean degraded) {}

  public record AdmissionResult(AdmissionDTO dto, MutualStatus mutualStatus) {}
}