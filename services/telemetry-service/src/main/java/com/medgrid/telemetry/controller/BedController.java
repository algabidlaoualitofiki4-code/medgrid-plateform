package com.medgrid.telemetry.controller;

import com.medgrid.telemetry.model.BedStatus;
import com.medgrid.telemetry.model.document.BedDocument;
import com.medgrid.telemetry.service.BedService;
import com.medgrid.telemetry.view.TelemetryMapper;
import com.medgrid.telemetry.view.dto.BedReservationRequest;
import com.medgrid.telemetry.view.dto.BedReservationResponse;
import com.medgrid.telemetry.view.dto.BedResponse;
import com.medgrid.telemetry.view.dto.BedStatusUpdateRequest;
import com.medgrid.telemetry.view.dto.BedSummaryResponse;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/lits")
public class BedController {

  private final BedService bedService;
  private final TelemetryMapper telemetryMapper;

  public BedController(BedService bedService, TelemetryMapper telemetryMapper) {
    this.bedService = bedService;
    this.telemetryMapper = telemetryMapper;
  }

  @GetMapping
  public List<BedResponse> listBeds(
      @RequestParam(required = false) String unitId,
      @RequestParam(required = false) BedStatus status,
      @RequestParam(required = false) String search) {
    return bedService.listBeds(unitId, status, search).stream()
        .map(telemetryMapper::toResponse)
        .toList();
  }

  @GetMapping("/disponibilite")
  public BedSummaryResponse availability(@RequestParam(required = false) String unitId) {
    var counts = bedService.countByStatus(unitId);
    long total = counts.values().stream().mapToLong(Long::longValue).sum();
    return new BedSummaryResponse(unitId, total, counts.get(BedStatus.LIBRE), counts);
  }

  @GetMapping("/{bedId}")
  public BedResponse getBed(@PathVariable String bedId) {
    return telemetryMapper.toResponse(bedService.getBed(bedId));
  }

  @PostMapping("/{bedId}/reservations")
  public ResponseEntity<BedReservationResponse> reserveBed(
      @PathVariable String bedId, @Valid @RequestBody BedReservationRequest request) {
    BedDocument reserved =
        bedService.reserveBed(request.unitId(), request.admissionId(), request.patientId(), bedId);
    BedReservationResponse response =
        new BedReservationResponse(
            UUID.randomUUID().toString(), telemetryMapper.toResponse(reserved), Instant.now());
    return ResponseEntity.status(HttpStatus.CREATED).body(response);
  }

  @PatchMapping("/{bedId}/statut")
  public BedResponse updateStatus(
      @PathVariable String bedId, @Valid @RequestBody BedStatusUpdateRequest request) {
    return telemetryMapper.toResponse(bedService.updateStatus(bedId, request));
  }
}
