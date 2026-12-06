package com.medgrid.admission.controller;

import com.medgrid.admission.dto.AdmissionCreateRequest;
import com.medgrid.admission.dto.AdmissionDTO;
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
   * Saga step 2: reserve a bed via telemetry-service gRPC.
   *
   * <p>HTTP status: - reserved -> 200, status LIT_RESERVE - refused -> 200, status REJETE (no bed
   * available) - degraded -> 202, status EN_ATTENTE_LIT (telemetry unreachable -> fallback)
   */
  @PostMapping("/{id}/reserve-bed")
  public ResponseEntity<AdmissionDTO> reserveBed(
      @PathVariable UUID id, @Valid @RequestBody ReserveBedRequest req) {
    AdmissionService.ReserveBedResult r = admissionService.reserveBed(id, req);
    HttpStatus status = r.degraded() ? HttpStatus.ACCEPTED : HttpStatus.OK;
    return ResponseEntity.status(status).body(r.dto());
  }
}
