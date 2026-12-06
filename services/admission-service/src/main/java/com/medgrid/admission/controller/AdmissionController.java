package com.medgrid.admission.controller;

import com.medgrid.admission.dto.AdmissionCreateRequest;
import com.medgrid.admission.dto.AdmissionDTO;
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

  @GetMapping("/{id}")
  public ResponseEntity<AdmissionDTO> getAdmissionById(@PathVariable UUID id) {
    AdmissionDTO admission = admissionService.getAdmissionById(id);
    return ResponseEntity.ok(admission);
  }

  @GetMapping("/patient/{patientId}")
  public ResponseEntity<List<AdmissionDTO>> getAdmissionsByPatient(@PathVariable UUID patientId) {
    List<AdmissionDTO> admissions = admissionService.getAdmissionsByPatient(patientId);
    return ResponseEntity.ok(admissions);
  }

  @PostMapping
  public ResponseEntity<AdmissionDTO> createAdmission(
      @Valid @RequestBody AdmissionCreateRequest request) {
    AdmissionDTO created = admissionService.createAdmission(request);
    return ResponseEntity.status(HttpStatus.CREATED).body(created);
  }
}
