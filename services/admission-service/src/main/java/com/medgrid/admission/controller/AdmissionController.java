package com.medgrid.admission.controller;
import com.medgrid.admission.dto.CloseAdmissionRequest;
import com.medgrid.admission.dto.AdmissionCreateRequest;
import com.medgrid.admission.dto.AdmissionDTO;
import com.medgrid.admission.dto.ConfirmAdmissionRequest;
import com.medgrid.admission.dto.ReserveBedRequest;
import com.medgrid.admission.service.AdmissionService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admissions")
public class AdmissionController {

  private final AdmissionService admissionService;

  public AdmissionController(AdmissionService admissionService) {
    this.admissionService = admissionService;
  }

  @PostMapping
  public ResponseEntity<AdmissionDTO> startAdmission(
      @Valid @RequestBody AdmissionCreateRequest req) {
    AdmissionDTO created = admissionService.startAdmission(req);
    return ResponseEntity.status(HttpStatus.CREATED).body(created);
  }

  @GetMapping("/{id}")
  public ResponseEntity<AdmissionDTO> getAdmission(@PathVariable UUID id) {
    return ResponseEntity.ok(admissionService.getAdmissionById(id));
  }

  @GetMapping
  public ResponseEntity<List<AdmissionDTO>> getByPatient(@RequestParam UUID patientId) {
    return ResponseEntity.ok(admissionService.getAdmissionsByPatient(patientId));
  }

  /**
   * Saga step 3: confirm an admission with mutual insurance validation.
   *
   * <p>The client MUST send an Idempotency-Key header. If the same key is replayed, the original
   * admission is returned without re-calling insurance.
   *
   * <p>HTTP status depends on the mutual status: - COVERED -> 200, status ADMIS - NOT_COVERED ->
   * 200, status REJETE - PENDING -> 202, status EN_ATTENTE_MUTUELLE (insurance service was
   * unavailable)
   */
  @PostMapping("/{id}/confirm")
  public ResponseEntity<AdmissionDTO> confirmAdmission(
      @PathVariable UUID id,
      @Valid @RequestBody ConfirmAdmissionRequest req,
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {

    AdmissionService.AdmissionResult result =
        admissionService.confirmAdmission(id, req, idempotencyKey);

    HttpStatus status =
        switch (result.mutualStatus()) {
          case COVERED, NOT_COVERED -> HttpStatus.OK;
          case PENDING, UNAVAILABLE -> HttpStatus.ACCEPTED;
        };
    return ResponseEntity.status(status).body(result.dto());
  }

  @PostMapping("/{id}/reserve-bed")
  public ResponseEntity<AdmissionDTO> reserveBed(
      @PathVariable UUID id, @Valid @RequestBody ReserveBedRequest req) {
    AdmissionService.ReserveBedResult result = admissionService.reserveBed(id, req);
    HttpStatus status = result.degraded() ? HttpStatus.ACCEPTED : HttpStatus.OK;
    return ResponseEntity.status(status).body(result.dto());
  }
  @PostMapping("/{id}/close")
  public ResponseEntity<AdmissionDTO> closeAdmission(
          @PathVariable UUID id,
          @Valid @RequestBody CloseAdmissionRequest req) {

    AdmissionDTO closed = admissionService.closeAdmission(id, req);
    return ResponseEntity.ok(closed);
  }
}
