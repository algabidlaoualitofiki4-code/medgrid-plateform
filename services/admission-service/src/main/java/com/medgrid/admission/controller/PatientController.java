package com.medgrid.admission.controller;

import com.medgrid.admission.dto.PatientDTO;
import com.medgrid.admission.service.PatientService;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/patients")
public class PatientController {

  private final PatientService patientService;

  public PatientController(PatientService patientService) {
    this.patientService = patientService;
  }

  @GetMapping("/{id}")
  public ResponseEntity<PatientDTO> getPatientById(@PathVariable UUID id) {
    PatientDTO patient = patientService.getPatientById(id);
    return ResponseEntity.ok(patient);
  }

  @GetMapping("/mrn/{mrn}")
  public ResponseEntity<PatientDTO> getPatientByMRN(@PathVariable String mrn) {
    PatientDTO patient = patientService.getPatientByMRN(mrn);
    return ResponseEntity.ok(patient);
  }

  @GetMapping("/search")
  public ResponseEntity<List<PatientDTO>> searchPatients(
      @RequestParam(required = false) String lastName,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate dateOfBirth) {
    List<PatientDTO> patients = patientService.searchPatients(lastName, dateOfBirth);
    return ResponseEntity.ok(patients);
  }

  @PostMapping
  public ResponseEntity<PatientDTO> createPatient(@RequestBody PatientDTO patientDTO) {
    PatientDTO created = patientService.createPatient(patientDTO);
    return ResponseEntity.status(HttpStatus.CREATED).body(created);
  }
}
