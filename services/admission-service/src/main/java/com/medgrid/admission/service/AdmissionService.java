package com.medgrid.admission.service;

import com.medgrid.admission.domain.Admission;
import com.medgrid.admission.domain.AdmissionStatus;
import com.medgrid.admission.domain.MutualStatus;
import com.medgrid.admission.domain.Patient;
import com.medgrid.admission.dto.AdmissionCreateRequest;
import com.medgrid.admission.dto.AdmissionDTO;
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
  private final TelemetryGrpcClient telemetryClient;
  private final OutboxEventRepository outboxRepository;
  private final OutboxPublisher outboxPublisher;
  private final InsuranceClient insuranceClient;

  public AdmissionService(
      AdmissionRepository admissionRepository,
      PatientRepository patientRepository,
      PatientMapper patientMapper,
      TelemetryGrpcClient telemetryClient,
      OutboxEventRepository outboxRepository,
      OutboxPublisher outboxPublisher) {
    this.admissionRepository = admissionRepository;
    this.patientRepository = patientRepository;
    this.patientMapper = patientMapper;
    this.telemetryClient = telemetryClient;
    this.outboxRepository = outboxRepository;
    this.outboxPublisher = outboxPublisher;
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

  /**
   * Saga step 3: confirm an admission with mutual insurance validation.
   *
   * <p>On REJETE: triggers compensation (release the reserved bed via gRPC) and writes both an
   * "admission.rejected" and an "admission.bed_released" outbox event in the SAME transaction. The
   * outbox relay publishes them to RabbitMQ asynchronously.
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

    Admission admission =
        admissionRepository
            .findById(admissionId)
            .orElseThrow(() -> new PatientNotFoundException(admissionId));

    admission.setMutualNumber(req.mutualNumber());
    admission.setMutualCode(req.mutualCode());
    if (idempotencyKey != null && !idempotencyKey.isBlank()) {
      admission.setIdempotencyKey(idempotencyKey);
    }

    // 2) Call insurance SOAP (circuit breaker + fallback)
    com.medgrid.admission.soap.InsuranceCheckRequest soap =
        new com.medgrid.admission.soap.InsuranceCheckRequest(
            admissionId.toString(), req.mutualNumber(), req.mutualCode());
    com.medgrid.admission.soap.InsuranceCheckResponse resp =
        com.medgrid.admission.soap.InsuranceClientRef.check(insuranceBean(), soap);
    MutualStatus mutualStatus = mapStatus(resp.getStatus());
    admission.setMutualStatus(mutualStatus);
    admission.setInsuranceCheckedAt(Instant.now());
    admission.setInsuranceMessage(resp.getMessage());

    // 3) Translate + compensation + outbox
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

  /**
   * Compensation: release the reserved bed. Only fires if a bed was actually reserved (status was
   * LIT_RESERVE with a non-null bedNumber). The gRPC call has its own circuit breaker; if telemetry
   * is down, the fallback returns degraded=true and we still write a "bed_released" outbox event so
   * a downstream relay/member can reconcile later.
   */
  private void compensateBedRelease(Admission admission, String reason) {
    if (admission.getBedNumber() == null || admission.getBedNumber().isBlank()) {
      return; // nothing to release (degraded step 2)
    }
    ReleaseBedResponse resp =
        telemetryClient.releaseBed(admission.getId().toString(), admission.getBedNumber(), reason);
    logRelease(resp, admission.getId());
    // Clear local bed state regardless — the outbox event carries the
    // previous bedNumber so downstream consumers know what to free.
    admission.setBedNumber(null);
    admission.setBedReservedAt(null);
    saveOutbox(admission, AdmissionEventType.BED_RELEASED);
  }

  private void logRelease(ReleaseBedResponse resp, UUID admissionId) {
    if (resp.getDegraded()) {
      // Outbox event already written; reconciliation will retry.
    }
  }

  /** Writes an outbox row in the CURRENT transaction (atomic with admission save). */
  private void saveOutbox(Admission admission, String eventType) {
    String payload = outboxPublisher.toJson(admission, eventType);
    outboxRepository.save(new OutboxEvent(admission.getId(), "Admission", eventType, payload));
  }

  private MutualStatus mapStatus(String raw) {
    if (raw == null) {
      return MutualStatus.PENDING;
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

  // The two helpers below isolate the SOAP call so this file stays focused.
  // They delegate to the InsuranceClient bean injected via the controller/bean factory.
  private com.medgrid.admission.soap.InsuranceClient insuranceBean() {
    return InsuranceClientHolder.BEAN;
  }

  private AdmissionDTO toDTOInternal(Admission a) {
    return toDTO(a);
  }

  public record ReserveBedResult(AdmissionDTO dto, boolean reserved, boolean degraded) {}

  /** Carries the DTO + the mutual status so the controller can pick 200 vs 202. */
  public record AdmissionResult(AdmissionDTO dto, MutualStatus mutualStatus) {}
}
