package com.medgrid.telemetry.controller;

import com.medgrid.telemetry.model.VitalType;
import com.medgrid.telemetry.service.VitalTelemetryService;
import com.medgrid.telemetry.view.TelemetryMapper;
import com.medgrid.telemetry.view.dto.VitalSeriesResponse;
import com.medgrid.telemetry.view.dto.VitalSignRequest;
import com.medgrid.telemetry.view.dto.VitalSignResponse;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/constantes")
public class VitalsController {

  private final VitalTelemetryService vitalTelemetryService;
  private final TelemetryMapper telemetryMapper;

  public VitalsController(
      VitalTelemetryService vitalTelemetryService, TelemetryMapper telemetryMapper) {
    this.vitalTelemetryService = vitalTelemetryService;
    this.telemetryMapper = telemetryMapper;
  }

  @PostMapping
  public ResponseEntity<VitalSignResponse> ingest(@Valid @RequestBody VitalSignRequest request) {
    var measurement =
        vitalTelemetryService.ingest(
            request.bedId(),
            request.patientId(),
            request.type(),
            request.value(),
            request.unit(),
            request.measuredAt());
    return ResponseEntity.status(HttpStatus.CREATED).body(telemetryMapper.toResponse(measurement));
  }

  @GetMapping
  public VitalSeriesResponse listMeasurements(
      @RequestParam String bedId,
      @RequestParam(required = false) VitalType type,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          Instant from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          Instant to,
      @RequestParam(defaultValue = "300") int limit) {
    List<VitalSignResponse> measurements =
        vitalTelemetryService.history(bedId, type, from, to, limit).stream()
            .map(telemetryMapper::toResponse)
            .toList();
    return new VitalSeriesResponse(bedId, from, to, measurements);
  }

  @GetMapping("/dernieres")
  public List<VitalSignResponse> latest(@RequestParam String bedId) {
    return vitalTelemetryService.latestForBed(bedId).stream()
        .map(telemetryMapper::toResponse)
        .toList();
  }

  @GetMapping("/historique")
  public VitalSeriesResponse history(
      @RequestParam String bedId,
      @RequestParam(required = false) VitalType type,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          Instant from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          Instant to,
      @RequestParam(defaultValue = "300") int limit) {
    return listMeasurements(bedId, type, from, to, limit);
  }
}
