package com.medgrid.simulator.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.medgrid.simulator.config.SimulatorProperties;
import com.medgrid.simulator.model.DeviceCatalog;
import com.medgrid.simulator.model.DeviceProfile;
import com.medgrid.simulator.model.IngestResult;
import com.medgrid.simulator.model.SimulationState;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class DeviceSimulationEngineTest {

  private DeviceSimulationEngine engine;

  @AfterEach
  void closeEngine() {
    if (engine != null) {
      engine.close();
    }
  }

  @Test
  void sustainsTwoHundredSamplesPerSecondForConfiguredDuration() throws Exception {
    AtomicLong sent = new AtomicLong();
    CountDownLatch expectedBatches = new CountDownLatch(20);
    VitalStreamer streamer =
        samples -> {
          sent.addAndGet(samples.size());
          expectedBatches.countDown();
          return new IngestResult(samples.size(), samples.size(), samples.size(), 0, "");
        };
    SimulatorProperties properties = new SimulatorProperties();
    engine =
        new DeviceSimulationEngine(
            new DeviceCatalog(), new VitalSampleGenerator(), streamer, properties);

    engine.start(List.of("USI-A-01"), List.of(), DeviceProfile.SURVEILLANCE, 200, 2);

    assertTrue(expectedBatches.await(4, TimeUnit.SECONDS));
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
    while (engine.snapshot().state() != SimulationState.STOPPED && System.nanoTime() < deadline) {
      Thread.sleep(10);
    }
    assertEquals(400, sent.get());
    assertEquals(400, engine.snapshot().generatedCount());
    assertEquals(400, engine.snapshot().persistedCount());
    assertEquals(SimulationState.STOPPED, engine.snapshot().state());
  }

  @Test
  void backsOffAfterGrpcFailureAndContinuesWithoutCrashingSimulation() throws Exception {
    CountDownLatch failedBatch = new CountDownLatch(1);
    VitalStreamer streamer =
        samples -> {
          failedBatch.countDown();
          return IngestResult.failed(samples.size(), "UNAVAILABLE");
        };
    engine =
        new DeviceSimulationEngine(
            new DeviceCatalog(), new VitalSampleGenerator(), streamer, new SimulatorProperties());

    engine.start(List.of("USI-A-01"), List.of(), DeviceProfile.NORMAL, 50, 3);

    assertTrue(failedBatch.await(2, TimeUnit.SECONDS));
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(1);
    while (engine.snapshot().state() != SimulationState.DEGRADED && System.nanoTime() < deadline) {
      Thread.sleep(5);
    }
    assertEquals(SimulationState.DEGRADED, engine.snapshot().state());
    assertEquals("UNAVAILABLE", engine.snapshot().lastError());
  }
}
