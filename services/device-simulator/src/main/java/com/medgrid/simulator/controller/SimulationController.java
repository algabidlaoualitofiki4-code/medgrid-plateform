package com.medgrid.simulator.controller;

import com.medgrid.simulator.config.SimulatorProperties;
import com.medgrid.simulator.model.DeviceSnapshot;
import com.medgrid.simulator.model.IngestResult;
import com.medgrid.simulator.model.SimulationSnapshot;
import com.medgrid.simulator.service.DeviceSimulationEngine;
import com.medgrid.simulator.view.BurstSimulationRequest;
import com.medgrid.simulator.view.DeviceSummaryResponse;
import com.medgrid.simulator.view.IngestBatchReport;
import com.medgrid.simulator.view.RateConfigRequest;
import com.medgrid.simulator.view.SimulationStatusResponse;
import com.medgrid.simulator.view.StartSimulationRequest;
import jakarta.validation.Valid;
import java.util.Collection;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/simulateur")
public class SimulationController {

  private final DeviceSimulationEngine engine;
  private final SimulatorProperties properties;

  public SimulationController(DeviceSimulationEngine engine, SimulatorProperties properties) {
    this.engine = engine;
    this.properties = properties;
  }

  @GetMapping("/statut")
  public SimulationStatusResponse status() {
    return toResponse(engine.snapshot());
  }

  @PostMapping("/demarrer")
  public SimulationStatusResponse start(
      @Valid @RequestBody(required = false) StartSimulationRequest request) {
    StartSimulationRequest options =
        request == null
            ? new StartSimulationRequest(
                null,
                null,
                null,
                properties.getDefaultRatePerSecond(),
                properties.getDefaultDurationSeconds())
            : request;
    return toResponse(
        engine.start(
            values(options.bedIds()),
            values(options.unitIds()),
            options.profile(),
            options.ratePerSecond(),
            options.durationSeconds()));
  }

  @PostMapping("/arreter")
  public SimulationStatusResponse stop() {
    return toResponse(engine.stop());
  }

  @PutMapping("/debit")
  public SimulationStatusResponse configureRate(@Valid @RequestBody RateConfigRequest request) {
    return toResponse(engine.configureRate(request.ratePerSecond(), request.durationSeconds()));
  }

  @GetMapping("/appareils")
  public List<DeviceSummaryResponse> devices(
      @RequestParam(required = false) String unitId, @RequestParam(required = false) String bedId) {
    Collection<String> unitIds = unitId == null || unitId.isBlank() ? List.of() : List.of(unitId);
    Collection<String> bedIds = bedId == null || bedId.isBlank() ? List.of() : List.of(bedId);
    return engine.devices(bedIds, unitIds).stream().map(this::toResponse).toList();
  }

  @PostMapping("/appareils/{deviceId}/deconnecter")
  public DeviceSummaryResponse disconnect(@PathVariable String deviceId) {
    return toResponse(engine.setDeviceConnected(deviceId, false));
  }

  @PostMapping("/appareils/{deviceId}/reconnecter")
  public DeviceSummaryResponse reconnect(@PathVariable String deviceId) {
    return toResponse(engine.setDeviceConnected(deviceId, true));
  }

  @PostMapping("/rafale")
  public IngestBatchReport burst(@Valid @RequestBody BurstSimulationRequest request) {
    IngestResult result =
        engine.burst(
            request.count(),
            values(request.bedIds()),
            values(request.unitIds()),
            request.profile());
    if (!result.succeeded()) {
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, result.error());
    }
    return new IngestBatchReport(
        request.count(),
        result.sentCount(),
        result.receivedCount(),
        result.persistedCount(),
        result.rejectedCount(),
        result.succeeded(),
        result.error());
  }

  private SimulationStatusResponse toResponse(SimulationSnapshot snapshot) {
    return new SimulationStatusResponse(
        snapshot.state(),
        snapshot.ratePerSecond(),
        snapshot.durationSeconds(),
        snapshot.selectedDeviceCount(),
        snapshot.connectedDeviceCount(),
        snapshot.generatedCount(),
        snapshot.sentCount(),
        snapshot.persistedCount(),
        snapshot.rejectedCount(),
        snapshot.failedBatches(),
        snapshot.startedAt(),
        snapshot.lastBatchAt(),
        snapshot.lastError());
  }

  private DeviceSummaryResponse toResponse(DeviceSnapshot snapshot) {
    return new DeviceSummaryResponse(
        snapshot.deviceId(),
        snapshot.bedId(),
        snapshot.unitId(),
        snapshot.patientId(),
        snapshot.profile(),
        snapshot.connected(),
        snapshot.generatedCount(),
        snapshot.sentCount(),
        snapshot.lastSeenAt());
  }

  private Collection<String> values(List<String> values) {
    return values == null ? List.of() : values;
  }
}
