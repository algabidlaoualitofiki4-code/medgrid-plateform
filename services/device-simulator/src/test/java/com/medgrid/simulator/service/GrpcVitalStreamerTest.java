package com.medgrid.simulator.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.medgrid.simulator.config.SimulatorProperties;
import com.medgrid.simulator.model.VitalSample;
import com.medgrid.simulator.model.VitalType;
import com.medgrid.telemetry.v1.IngestSummary;
import com.medgrid.telemetry.v1.TelemetryServiceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.stub.StreamObserver;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class GrpcVitalStreamerTest {

  private Server server;
  private ManagedChannel channel;

  @AfterEach
  void closeGrpc() throws Exception {
    if (channel != null) {
      channel.shutdownNow().awaitTermination(2, TimeUnit.SECONDS);
    }
    if (server != null) {
      server.shutdownNow().awaitTermination(2, TimeUnit.SECONDS);
    }
  }

  @Test
  void streamsAllSamplesAndMapsTheTelemetrySummary() throws Exception {
    AtomicLong received = new AtomicLong();
    server =
        ServerBuilder.forPort(0)
            .addService(
                new TelemetryServiceGrpc.TelemetryServiceImplBase() {
                  @Override
                  public StreamObserver<com.medgrid.telemetry.v1.VitalSign> ingestVitals(
                      StreamObserver<IngestSummary> observer) {
                    return new StreamObserver<>() {
                      @Override
                      public void onNext(com.medgrid.telemetry.v1.VitalSign sample) {
                        assertEquals(
                            com.medgrid.telemetry.v1.VitalType.HEART_RATE, sample.getType());
                        assertEquals("SIM-USI-A-01", sample.getDeviceId());
                        assertTrue(sample.hasMeasuredAt());
                        received.incrementAndGet();
                      }

                      @Override
                      public void onError(Throwable error) {}

                      @Override
                      public void onCompleted() {
                        observer.onNext(
                            IngestSummary.newBuilder()
                                .setReceivedCount(received.get())
                                .setPersistedCount(received.get() - 1)
                                .setRejectedCount(1)
                                .build());
                        observer.onCompleted();
                      }
                    };
                  }
                })
            .build()
            .start();
    channel =
        ManagedChannelBuilder.forAddress("127.0.0.1", server.getPort()).usePlaintext().build();
    SimulatorProperties properties = new SimulatorProperties();
    properties.getTelemetry().setDeadline(java.time.Duration.ofSeconds(2));
    GrpcVitalStreamer streamer = new GrpcVitalStreamer(channel, properties);

    var result = streamer.send(List.of(sample(), sample()));

    assertTrue(result.succeeded());
    assertEquals(2, result.sentCount());
    assertEquals(2, result.receivedCount());
    assertEquals(1, result.persistedCount());
    assertEquals(1, result.rejectedCount());
  }

  @Test
  void reportsUnavailableWithoutWaitingIndefinitely() {
    channel = ManagedChannelBuilder.forAddress("127.0.0.1", 1).usePlaintext().build();
    SimulatorProperties properties = new SimulatorProperties();
    properties.getTelemetry().setDeadline(java.time.Duration.ofSeconds(1));
    GrpcVitalStreamer streamer = new GrpcVitalStreamer(channel, properties);
    long startedAt = System.nanoTime();

    var result = streamer.send(List.of(sample()));

    assertFalse(result.succeeded());
    assertTrue(TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - startedAt) < 3);
  }

  private VitalSample sample() {
    return new VitalSample(
        "SIM-USI-A-01", "USI-A-01", "SIM-PAT-001", VitalType.HEART_RATE, 76, "bpm", Instant.now());
  }
}
