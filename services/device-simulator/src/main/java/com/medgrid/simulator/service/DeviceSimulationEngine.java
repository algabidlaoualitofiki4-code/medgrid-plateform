package com.medgrid.simulator.service;

import com.medgrid.simulator.config.SimulatorProperties;
import com.medgrid.simulator.model.DeviceCatalog;
import com.medgrid.simulator.model.DeviceProfile;
import com.medgrid.simulator.model.DeviceSnapshot;
import com.medgrid.simulator.model.IngestResult;
import com.medgrid.simulator.model.SimulatedDevice;
import com.medgrid.simulator.model.SimulationSnapshot;
import com.medgrid.simulator.model.SimulationState;
import com.medgrid.simulator.model.VitalSample;
import com.medgrid.simulator.model.VitalType;
import jakarta.annotation.PreDestroy;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class DeviceSimulationEngine {

  private static final long MAX_BACKOFF_SECONDS = 30;
  private static final VitalType[] VITAL_TYPES = VitalType.values();

  private final DeviceCatalog catalog;
  private final VitalSampleGenerator generator;
  private final VitalStreamer streamer;
  private final SimulatorProperties properties;
  private final ScheduledExecutorService scheduler;
  private final AtomicReference<SimulationState> state =
          new AtomicReference<>(SimulationState.STOPPED);
  private final AtomicBoolean emissionInProgress = new AtomicBoolean();
  private final AtomicLong generatedCount = new AtomicLong();
  private final AtomicLong sentCount = new AtomicLong();
  private final AtomicLong persistedCount = new AtomicLong();
  private final AtomicLong rejectedCount = new AtomicLong();
  private final AtomicLong failedBatches = new AtomicLong();

  private volatile List<SimulatedDevice> selectedDevices;
  private volatile int ratePerSecond;
  private volatile int durationSeconds;
  private volatile Instant startedAt;
  private volatile Instant lastBatchAt;
  private volatile String lastError = "";
  private volatile long nextRetryNanos;
  private volatile long backoffSeconds = 1;
  private volatile long sequence;
  private volatile long runEndsAtNanos;
  private int rateRemainder;
  private ScheduledFuture<?> emissionTask;
  private ScheduledFuture<?> stopTask;

  @Autowired
  public DeviceSimulationEngine(
          DeviceCatalog catalog,
          VitalSampleGenerator generator,
          VitalStreamer streamer,
          SimulatorProperties properties) {
    this(
            catalog,
            generator,
            streamer,
            properties,
            java.util.concurrent.Executors.newScheduledThreadPool(
                    2,
                    runnable -> {
                      Thread thread = new Thread(runnable, "device-simulation");
                      thread.setDaemon(true);
                      return thread;
                    }));
  }

  DeviceSimulationEngine(
          DeviceCatalog catalog,
          VitalSampleGenerator generator,
          VitalStreamer streamer,
          SimulatorProperties properties,
          ScheduledExecutorService scheduler) {
    this.catalog = catalog;
    this.generator = generator;
    this.streamer = streamer;
    this.properties = properties;
    this.scheduler = scheduler;
    this.selectedDevices = catalog.all();
    this.ratePerSecond = properties.getDefaultRatePerSecond();
    this.durationSeconds = properties.getDefaultDurationSeconds();
  }

  public synchronized SimulationSnapshot start(
          Collection<String> bedIds,
          Collection<String> unitIds,
          DeviceProfile profile,
          Integer requestedRate,
          Integer requestedDuration) {
    if (emissionInProgress.get()) {
      throw new SimulationConflictException("The previous ingestion batch is still completing");
    }
    if (state.get() != SimulationState.STOPPED) {
      throw new SimulationConflictException("A simulation is already running");
    }
    int resolvedRate = requestedRate == null ? properties.getDefaultRatePerSecond() : requestedRate;
    int resolvedDuration =
            requestedDuration == null ? properties.getDefaultDurationSeconds() : requestedDuration;
    validateRate(resolvedRate);
    validateDuration(resolvedDuration);
    List<SimulatedDevice> devices = catalog.select(bedIds, unitIds);
    catalog.applyProfile(devices, profile == null ? DeviceProfile.NORMAL : profile);
    selectedDevices = devices;
    ratePerSecond = resolvedRate;
    durationSeconds = resolvedDuration;
    startedAt = Instant.now();
    lastBatchAt = null;
    lastError = "";
    nextRetryNanos = 0;
    backoffSeconds = 1;
    rateRemainder = 0;
    runEndsAtNanos = System.nanoTime() + TimeUnit.SECONDS.toNanos(resolvedDuration);
    state.set(SimulationState.RUNNING);
    scheduleTasks(resolvedDuration);
    return snapshot();
  }

  public synchronized SimulationSnapshot stop() {
    stopTasks();
    state.set(SimulationState.STOPPED);
    return snapshot();
  }

  public synchronized SimulationSnapshot configureRate(int rate, Integer duration) {
    validateRate(rate);
    if (duration != null) {
      validateDuration(duration);
    }
    if (state.get() != SimulationState.STOPPED && emissionInProgress.get()) {
      throw new SimulationConflictException("Wait for the current ingestion batch before changing the rate");
    }
    ratePerSecond = rate;
    if (duration != null) {
      durationSeconds = duration;
    }
    if (state.get() != SimulationState.STOPPED) {
      stopTasks();
      startedAt = Instant.now();
      nextRetryNanos = 0;
      backoffSeconds = 1;
      rateRemainder = 0;
      runEndsAtNanos = System.nanoTime() + TimeUnit.SECONDS.toNanos(durationSeconds);
      state.set(SimulationState.RUNNING);
      scheduleTasks(durationSeconds);
    }
    return snapshot();
  }

  public synchronized IngestResult burst(
          int count, Collection<String> bedIds, Collection<String> unitIds, DeviceProfile profile) {
    if (!emissionInProgress.compareAndSet(false, true)) {
      throw new SimulationConflictException("A telemetry ingestion batch is already in progress");
    }
    try {
      return sendBurst(count, bedIds, unitIds, profile);
    } finally {
      emissionInProgress.set(false);
    }
  }

  private IngestResult sendBurst(
          int count, Collection<String> bedIds, Collection<String> unitIds, DeviceProfile profile) {
    validateRate(count);
    List<SimulatedDevice> devices = catalog.select(bedIds, unitIds);
    if (profile != null) {
      catalog.applyProfile(devices, profile);
    }
    List<VitalSample> samples = generateSamples(devices, count);
    if (samples.size() != count) {
      throw new SimulationConflictException("No connected device is available for the burst");
    }
    generatedCount.addAndGet(samples.size());
    IngestResult result = streamer.send(samples);
    applyResult(samples, result);
    return result;
  }

  public SimulationSnapshot snapshot() {
    return new SimulationSnapshot(
            state.get(),
            ratePerSecond,
            durationSeconds,
            selectedDevices.size(),
            (int) selectedDevices.stream().filter(SimulatedDevice::isConnected).count(),
            generatedCount.get(),
            sentCount.get(),
            persistedCount.get(),
            rejectedCount.get(),
            failedBatches.get(),
            startedAt,
            lastBatchAt,
            lastError);
  }

  public List<DeviceSnapshot> devices(Collection<String> bedIds, Collection<String> unitIds) {
    return catalog.select(bedIds, unitIds).stream().map(this::snapshot).toList();
  }

  public DeviceSnapshot setDeviceConnected(String deviceId, boolean connected) {
    SimulatedDevice device = catalog.getByDeviceId(deviceId);
    device.setConnected(connected);
    return snapshot(device);
  }

  private synchronized void scheduleTasks(int duration) {
    emissionTask =
            scheduler.scheduleAtFixedRate(this::emitPeriodSafely, 0, 100, TimeUnit.MILLISECONDS);
    stopTask = scheduler.schedule(this::finishRun, duration, TimeUnit.SECONDS);
  }

  private synchronized void stopTasks() {
    if (emissionTask != null) {
      emissionTask.cancel(false);
      emissionTask = null;
    }
    if (stopTask != null) {
      stopTask.cancel(false);
      stopTask = null;
    }
  }

  private synchronized void finishRun() {
    stopTasks();
    state.set(SimulationState.STOPPED);
  }

  private void emitPeriodSafely() {
    if (!emissionInProgress.compareAndSet(false, true)) {
      return;
    }
    try {
      emitPeriod();
    } catch (RuntimeException exception) {
      recordFailure(exception.getMessage());
    } finally {
      emissionInProgress.set(false);
    }
  }

  private void emitPeriod() {
    if (state.get() == SimulationState.STOPPED) {
      return;
    }
    if (System.nanoTime() >= runEndsAtNanos) {
      finishRun();
      return;
    }
    if (System.nanoTime() < nextRetryNanos) {
      return;
    }
    int samplesThisTick = ratePerSecond / 10;
    rateRemainder += ratePerSecond % 10;
    if (rateRemainder >= 10) {
      samplesThisTick++;
      rateRemainder -= 10;
    }
    if (samplesThisTick == 0) {
      return;
    }
    List<VitalSample> samples = generateSamples(selectedDevices, samplesThisTick);
    if (samples.isEmpty()) {
      return;
    }
    generatedCount.addAndGet(samples.size());
    IngestResult result = streamer.send(samples);
    applyResult(samples, result);
  }

  private List<VitalSample> generateSamples(List<SimulatedDevice> devices, int count) {
    if (devices.isEmpty()) {
      return List.of();
    }
    List<SimulatedDevice> connected =
            devices.stream().filter(SimulatedDevice::isConnected).toList();
    if (connected.isEmpty()) {
      return List.of();
    }
    List<VitalSample> samples = new ArrayList<>(count);
    for (int index = 0; index < count; index++) {
      SimulatedDevice device = connected.get((int) (sequence % connected.size()));
      VitalType type = VITAL_TYPES[(int) (sequence % VITAL_TYPES.length)];
      sequence++;
      samples.add(generator.generate(device, type));
      device.incrementGenerated();
      device.markSeen(Instant.now());
    }
    return samples;
  }

  private void applyResult(List<VitalSample> samples, IngestResult result) {
    sentCount.addAndGet(result.sentCount());
    persistedCount.addAndGet(result.persistedCount());
    rejectedCount.addAndGet(result.rejectedCount());
    lastBatchAt = Instant.now();
    if (result.sentCount() > 0) {
      var sentByDevice =
              samples.stream()
                      .limit(result.sentCount())
                      .collect(Collectors.groupingBy(VitalSample::deviceId, Collectors.counting()));
      sentByDevice.forEach((deviceId, count) -> catalog.getByDeviceId(deviceId).addSent(count));
    }
    if (!result.succeeded()) {
      if (state.get() == SimulationState.STOPPED) {
        failedBatches.incrementAndGet();
        lastError = result.error();
      } else {
        recordFailure(result.error());
      }
      return;
    }
    if (result.rejectedCount() > 0) {
      lastError = "%d sample(s) rejected by telemetry-service".formatted(result.rejectedCount());
    } else {
      lastError = "";
    }
    backoffSeconds = 1;
    nextRetryNanos = 0;
    if (state.get() == SimulationState.DEGRADED) {
      state.set(SimulationState.RUNNING);
    }
  }

  private synchronized void recordFailure(String detail) {
    failedBatches.incrementAndGet();
    lastError = detail == null || detail.isBlank() ? "Telemetry gRPC request failed" : detail;
    if (state.get() != SimulationState.STOPPED) {
      state.set(SimulationState.DEGRADED);
      nextRetryNanos = System.nanoTime() + TimeUnit.SECONDS.toNanos(backoffSeconds);
      backoffSeconds = Math.min(MAX_BACKOFF_SECONDS, backoffSeconds * 2);
    }
  }

  private DeviceSnapshot snapshot(SimulatedDevice device) {
    return new DeviceSnapshot(
            device.getDeviceId(),
            device.getBedId(),
            device.getUnitId(),
            device.getPatientId(),
            device.getProfile(),
            device.isConnected(),
            device.getGeneratedCount(),
            device.getSentCount(),
            device.getLastSeenAt());
  }

  private void validateRate(int rate) {
    if (rate < 1 || rate > properties.getMaxRatePerSecond()) {
      throw new IllegalArgumentException(
              "ratePerSecond must be between 1 and %d".formatted(properties.getMaxRatePerSecond()));
    }
  }

  private void validateDuration(int duration) {
    if (duration < 1 || duration > properties.getMaxDurationSeconds()) {
      throw new IllegalArgumentException(
              "durationSeconds must be between 1 and %d".formatted(properties.getMaxDurationSeconds()));
    }
  }

  @PreDestroy
  public void close() {
    stop();
    scheduler.shutdownNow();
  }
}