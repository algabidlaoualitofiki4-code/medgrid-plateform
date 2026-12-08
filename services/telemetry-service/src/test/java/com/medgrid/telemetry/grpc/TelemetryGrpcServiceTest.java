package com.medgrid.telemetry.grpc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.protobuf.Timestamp;
import com.medgrid.telemetry.model.BedStatus;
import com.medgrid.telemetry.model.ClinicalSeverity;
import com.medgrid.telemetry.model.VitalType;
import com.medgrid.telemetry.model.document.BedDocument;
import com.medgrid.telemetry.model.document.VitalMeasurementDocument;
import com.medgrid.telemetry.model.document.VitalMeasurementDocument.VitalMetadata;
import com.medgrid.telemetry.service.BedService;
import com.medgrid.telemetry.service.VitalTelemetryService;
import com.medgrid.telemetry.v1.BedAvailability;
import com.medgrid.telemetry.v1.BedQuery;
import com.medgrid.telemetry.v1.BedReservation;
import com.medgrid.telemetry.v1.IngestSummary;
import com.medgrid.telemetry.v1.ReleaseBedRequest;
import com.medgrid.telemetry.v1.ReleaseBedResponse;
import com.medgrid.telemetry.v1.ReserveBedRequest;
import com.medgrid.telemetry.v1.VitalSign;
import com.medgrid.telemetry.v1.VitalsFilter;
import com.medgrid.telemetry.view.TelemetryMapper;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TelemetryGrpcServiceTest {

  @Test
  void implementsUnaryBedOperationsAndStreamsVitalsByRequestedBeds() {
    FakeBedService bedService = new FakeBedService();
    FakeVitalTelemetryService vitalService = new FakeVitalTelemetryService();
    TelemetryGrpcService service =
        new TelemetryGrpcService(bedService, vitalService, new TelemetryMapper());

    RecordingObserver<BedAvailability> availability = new RecordingObserver<>();
    service.checkBedAvailability(BedQuery.newBuilder().setUnitId("USI-A").build(), availability);
    assertEquals(1, availability.values.get(0).getAvailableCount());
    assertEquals("USI-A-01", availability.values.get(0).getAvailableBedIds(0));
    assertTrue(availability.completed);

    RecordingObserver<BedReservation> reservation = new RecordingObserver<>();
    service.reserveBed(
        ReserveBedRequest.newBuilder()
            .setUnitId("USI-A")
            .setAdmissionId("ADM-1")
            .setPreferredBedId("USI-A-01")
            .build(),
        reservation);
    assertEquals("USI-A-01", reservation.values.get(0).getBedId());
    assertEquals(BedStatus.OCCUPE, bedService.reservedBed.getStatus());

    RecordingObserver<ReleaseBedResponse> release = new RecordingObserver<>();
    service.releaseBed(
        ReleaseBedRequest.newBuilder().setBedId("USI-A-01").setAdmissionId("ADM-1").build(),
        release);
    assertEquals(
        com.medgrid.telemetry.v1.BedStatus.NETTOYAGE, release.values.get(0).getNewStatus());

    RecordingObserver<VitalSign> stream = new RecordingObserver<>();
    service.streamVitals(
        VitalsFilter.newBuilder().addBedIds("USI-A-01").addBedIds("USI-A-02").build(), stream);
    assertEquals(List.of("USI-A-01", "USI-A-02"), vitalService.requestedBedIds);
    assertEquals(2, stream.values.size());
    assertTrue(stream.completed);
  }

  @Test
  void clientStreamingReturnsReceivedPersistedAndRejectedCounts() {
    FakeVitalTelemetryService vitalService = new FakeVitalTelemetryService();
    TelemetryGrpcService service =
        new TelemetryGrpcService(new FakeBedService(), vitalService, new TelemetryMapper());
    RecordingObserver<IngestSummary> summary = new RecordingObserver<>();
    StreamObserver<VitalSign> input = service.ingestVitals(summary);
    Timestamp measuredAt = Timestamp.newBuilder().setSeconds(1_700_000_000L).build();

    input.onNext(
        VitalSign.newBuilder()
            .setBedId("USI-A-01")
            .setType(com.medgrid.telemetry.v1.VitalType.HEART_RATE)
            .setValue(76)
            .setUnit("bpm")
            .setDeviceId("SIM-USI-A-01")
            .setMeasuredAt(measuredAt)
            .build());
    input.onNext(
        VitalSign.newBuilder()
            .setBedId("USI-A-01")
            .setType(com.medgrid.telemetry.v1.VitalType.VITAL_TYPE_UNSPECIFIED)
            .setValue(76)
            .setUnit("bpm")
            .setMeasuredAt(measuredAt)
            .build());
    input.onCompleted();

    IngestSummary result = summary.values.get(0);
    assertEquals(2, result.getReceivedCount());
    assertEquals(1, result.getPersistedCount());
    assertEquals(1, result.getRejectedCount());
    assertEquals(1, vitalService.persistedMeasurementCount);
    assertEquals("SIM-USI-A-01", vitalService.deviceIds.get(0));
    assertTrue(summary.completed);
  }

  @Test
  void rejectsStreamFilterWithTooManyBeds() {
    TelemetryGrpcService service =
        new TelemetryGrpcService(
            new FakeBedService(), new FakeVitalTelemetryService(), new TelemetryMapper());
    VitalsFilter.Builder filter = VitalsFilter.newBuilder();
    for (int index = 0; index < 101; index++) {
      filter.addBedIds("USI-A-%02d".formatted(index));
    }
    RecordingObserver<VitalSign> response = new RecordingObserver<>();

    service.streamVitals(filter.build(), response);

    assertEquals(Status.Code.INVALID_ARGUMENT, Status.fromThrowable(response.error).getCode());
  }

  private static class FakeBedService extends BedService {

    private final BedDocument reservedBed =
        new BedDocument("USI-A-01", "USI-A", BedStatus.OCCUPE, ClinicalSeverity.NORMAL);

    private FakeBedService() {
      super(null);
      reservedBed.setAdmissionId("ADM-1");
    }

    @Override
    public List<BedDocument> getAvailableBeds(String unitId) {
      return List.of(new BedDocument("USI-A-01", unitId, BedStatus.LIBRE));
    }

    @Override
    public BedDocument reserveBed(
        String unitId, String admissionId, String patientId, String preferredBedId) {
      return reservedBed;
    }

    @Override
    public BedDocument releaseBed(String bedId, String admissionId) {
      return new BedDocument(bedId, "USI-A", BedStatus.NETTOYAGE, ClinicalSeverity.NORMAL);
    }
  }

  private static class FakeVitalTelemetryService extends VitalTelemetryService {

    private final List<String> requestedBedIds = new ArrayList<>();
    private final List<String> deviceIds = new ArrayList<>();
    private int persistedMeasurementCount;

    private FakeVitalTelemetryService() {
      super(null, null);
    }

    @Override
    public VitalMeasurementDocument ingest(
        String bedId,
        String patientId,
        VitalType type,
        double value,
        String unit,
        Instant measuredAt,
        String deviceId) {
      persistedMeasurementCount++;
      deviceIds.add(deviceId);
      return new VitalMeasurementDocument(
          new VitalMetadata(bedId, patientId, type, unit, deviceId), value, measuredAt);
    }

    @Override
    public List<VitalMeasurementDocument> history(
        String bedId, VitalType type, Instant from, Instant to, int requestedLimit) {
      requestedBedIds.add(bedId);
      return List.of(
          new VitalMeasurementDocument(
              new VitalMetadata(bedId, "", VitalType.HEART_RATE, "bpm"), 76, Instant.now()));
    }
  }

  private static class RecordingObserver<T> implements StreamObserver<T> {

    private final List<T> values = new ArrayList<>();
    private Throwable error;
    private boolean completed;

    @Override
    public void onNext(T value) {
      values.add(value);
    }

    @Override
    public void onError(Throwable throwable) {
      error = throwable;
    }

    @Override
    public void onCompleted() {
      completed = true;
    }
  }
}
