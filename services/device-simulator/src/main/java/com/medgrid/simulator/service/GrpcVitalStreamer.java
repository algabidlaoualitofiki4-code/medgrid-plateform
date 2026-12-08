package com.medgrid.simulator.service;

import com.google.protobuf.Timestamp;
import com.medgrid.simulator.config.SimulatorProperties;
import com.medgrid.simulator.model.IngestResult;
import com.medgrid.simulator.model.VitalSample;
import com.medgrid.telemetry.v1.IngestSummary;
import com.medgrid.telemetry.v1.TelemetryServiceGrpc;
import com.medgrid.telemetry.v1.VitalSign;
import io.grpc.ManagedChannel;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.stereotype.Component;

@Component
public class GrpcVitalStreamer implements VitalStreamer {

  private final ManagedChannel channel;
  private final SimulatorProperties properties;

  public GrpcVitalStreamer(ManagedChannel channel, SimulatorProperties properties) {
    this.channel = channel;
    this.properties = properties;
  }

  @Override
  public IngestResult send(List<VitalSample> samples) {
    if (samples.isEmpty()) {
      return new IngestResult(0, 0, 0, 0, "");
    }
    CountDownLatch completed = new CountDownLatch(1);
    AtomicReference<IngestSummary> summary = new AtomicReference<>();
    AtomicReference<Throwable> failure = new AtomicReference<>();
    long sent = 0;
    try {
      StreamObserver<VitalSign> request =
          TelemetryServiceGrpc.newStub(channel)
              .withDeadlineAfter(
                  properties.getTelemetry().getDeadline().toMillis(), TimeUnit.MILLISECONDS)
              .ingestVitals(
                  new StreamObserver<>() {
                    @Override
                    public void onNext(IngestSummary value) {
                      summary.set(value);
                    }

                    @Override
                    public void onError(Throwable error) {
                      failure.set(error);
                      completed.countDown();
                    }

                    @Override
                    public void onCompleted() {
                      completed.countDown();
                    }
                  });
      for (VitalSample sample : samples) {
        request.onNext(toProto(sample));
        sent++;
      }
      request.onCompleted();
      boolean finished =
          completed.await(
              properties.getTelemetry().getDeadline().toMillis() + 250, TimeUnit.MILLISECONDS);
      if (!finished) {
        return IngestResult.failed(sent, "gRPC ingestion timed out");
      }
      if (failure.get() != null) {
        return IngestResult.failed(sent, describe(failure.get()));
      }
      IngestSummary result = summary.get();
      if (result == null) {
        return IngestResult.failed(sent, "gRPC stream completed without an ingestion summary");
      }
      return new IngestResult(
          sent,
          result.getReceivedCount(),
          result.getPersistedCount(),
          result.getRejectedCount(),
          "");
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      return IngestResult.failed(sent, "Interrupted while waiting for gRPC ingestion");
    } catch (RuntimeException exception) {
      return IngestResult.failed(sent, describe(exception));
    }
  }

  private VitalSign toProto(VitalSample sample) {
    Timestamp timestamp =
        Timestamp.newBuilder()
            .setSeconds(sample.measuredAt().getEpochSecond())
            .setNanos(sample.measuredAt().getNano())
            .build();
    return VitalSign.newBuilder()
        .setBedId(sample.bedId())
        .setPatientId(sample.patientId())
        .setType(com.medgrid.telemetry.v1.VitalType.valueOf(sample.type().name()))
        .setValue(sample.value())
        .setUnit(sample.unit())
        .setMeasuredAt(timestamp)
        .setDeviceId(sample.deviceId())
        .build();
  }

  private String describe(Throwable error) {
    Status status = Status.fromThrowable(error);
    String description = status.getDescription();
    if (description != null && !description.isBlank()) {
      return "%s: %s".formatted(status.getCode(), description);
    }
    if (status.getCode() != Status.Code.UNKNOWN) {
      return status.getCode().toString();
    }
    return error.getMessage() == null ? "gRPC ingestion failed" : error.getMessage();
  }
}
