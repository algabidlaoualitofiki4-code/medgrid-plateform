package com.medgrid.telemetry.grpc;

import com.medgrid.telemetry.model.document.BedDocument;
import com.medgrid.telemetry.model.document.VitalMeasurementDocument;
import com.medgrid.telemetry.service.BedConflictException;
import com.medgrid.telemetry.service.BedNotFoundException;
import com.medgrid.telemetry.service.BedService;
import com.medgrid.telemetry.service.VitalTelemetryService;
import com.medgrid.telemetry.v1.BedAvailability;
import com.medgrid.telemetry.v1.BedQuery;
import com.medgrid.telemetry.v1.BedReservation;
import com.medgrid.telemetry.v1.ReleaseBedRequest;
import com.medgrid.telemetry.v1.ReleaseBedResponse;
import com.medgrid.telemetry.v1.ReserveBedRequest;
import com.medgrid.telemetry.v1.TelemetryServiceGrpc;
import com.medgrid.telemetry.v1.VitalSign;
import com.medgrid.telemetry.v1.VitalsFilter;
import com.medgrid.telemetry.view.TelemetryMapper;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import java.time.Instant;
import java.util.List;
import net.devh.boot.grpc.server.service.GrpcService;
import org.springframework.dao.DataAccessException;

@GrpcService
public class TelemetryGrpcService extends TelemetryServiceGrpc.TelemetryServiceImplBase {

  private static final int STREAM_LIMIT_PER_BED = 2_000;

  private final BedService bedService;
  private final VitalTelemetryService vitalTelemetryService;
  private final TelemetryMapper telemetryMapper;

  public TelemetryGrpcService(
      BedService bedService,
      VitalTelemetryService vitalTelemetryService,
      TelemetryMapper telemetryMapper) {
    this.bedService = bedService;
    this.vitalTelemetryService = vitalTelemetryService;
    this.telemetryMapper = telemetryMapper;
  }

  @Override
  public void checkBedAvailability(
      BedQuery request, StreamObserver<BedAvailability> responseObserver) {
    if (request.getUnitId().isBlank()) {
      responseObserver.onError(
          Status.INVALID_ARGUMENT.withDescription("unit_id is required").asRuntimeException());
      return;
    }
    try {
      List<BedDocument> beds = bedService.getAvailableBeds(request.getUnitId());
      responseObserver.onNext(
          BedAvailability.newBuilder()
              .setUnitId(request.getUnitId())
              .setAvailableCount(beds.size())
              .addAllAvailableBedIds(beds.stream().map(BedDocument::getBedId).toList())
              .build());
      responseObserver.onCompleted();
    } catch (DataAccessException exception) {
      responseObserver.onError(unavailable(exception));
    }
  }

  @Override
  public void reserveBed(
      ReserveBedRequest request, StreamObserver<BedReservation> responseObserver) {
    try {
      BedDocument bed =
          bedService.reserveBed(
              request.getUnitId(),
              request.getAdmissionId(),
              request.getPatientId(),
              request.getPreferredBedId());
      responseObserver.onNext(
          telemetryMapper.toProtoReservation(java.util.UUID.randomUUID().toString(), bed));
      responseObserver.onCompleted();
    } catch (BedNotFoundException exception) {
      responseObserver.onError(
          Status.NOT_FOUND.withDescription(exception.getMessage()).asRuntimeException());
    } catch (BedConflictException exception) {
      responseObserver.onError(
          Status.FAILED_PRECONDITION.withDescription(exception.getMessage()).asRuntimeException());
    } catch (IllegalArgumentException exception) {
      responseObserver.onError(
          Status.INVALID_ARGUMENT.withDescription(exception.getMessage()).asRuntimeException());
    } catch (DataAccessException exception) {
      responseObserver.onError(unavailable(exception));
    }
  }

  @Override
  public void releaseBed(
      ReleaseBedRequest request, StreamObserver<ReleaseBedResponse> responseObserver) {
    try {
      BedDocument bed = bedService.releaseBed(request.getBedId(), request.getAdmissionId());
      responseObserver.onNext(
          ReleaseBedResponse.newBuilder()
              .setBedId(bed.getBedId())
              .setNewStatus(telemetryMapper.toProto(bed))
              .build());
      responseObserver.onCompleted();
    } catch (BedNotFoundException exception) {
      responseObserver.onError(
          Status.NOT_FOUND.withDescription(exception.getMessage()).asRuntimeException());
    } catch (BedConflictException exception) {
      responseObserver.onError(
          Status.FAILED_PRECONDITION.withDescription(exception.getMessage()).asRuntimeException());
    } catch (IllegalArgumentException exception) {
      responseObserver.onError(
          Status.INVALID_ARGUMENT.withDescription(exception.getMessage()).asRuntimeException());
    } catch (DataAccessException exception) {
      responseObserver.onError(unavailable(exception));
    }
  }

  @Override
  public void streamVitals(VitalsFilter request, StreamObserver<VitalSign> responseObserver) {
    if (request.getBedIdsCount() == 0) {
      responseObserver.onError(
          Status.INVALID_ARGUMENT
              .withDescription("At least one bed_id is required")
              .asRuntimeException());
      return;
    }
    if (request.getBedIdsCount() > 100) {
      responseObserver.onError(
          Status.INVALID_ARGUMENT
              .withDescription("At most 100 bed_ids can be requested")
              .asRuntimeException());
      return;
    }
    if (request.getBedIdsList().stream().anyMatch(String::isBlank)) {
      responseObserver.onError(
          Status.INVALID_ARGUMENT
              .withDescription("bed_ids cannot contain blank values")
              .asRuntimeException());
      return;
    }
    try {
      Instant to = Instant.now();
      for (String bedId : request.getBedIdsList()) {
        List<VitalMeasurementDocument> measurements =
            vitalTelemetryService.history(bedId, null, null, to, STREAM_LIMIT_PER_BED);
        for (VitalMeasurementDocument measurement : measurements) {
          responseObserver.onNext(telemetryMapper.toProto(measurement));
        }
      }
      responseObserver.onCompleted();
    } catch (DataAccessException exception) {
      responseObserver.onError(unavailable(exception));
    } catch (IllegalArgumentException exception) {
      responseObserver.onError(
          Status.INVALID_ARGUMENT.withDescription(exception.getMessage()).asRuntimeException());
    }
  }

  @Override
  public StreamObserver<VitalSign> ingestVitals(
      StreamObserver<com.medgrid.telemetry.v1.IngestSummary> responseObserver) {
    return new StreamObserver<>() {
      private long received;
      private long persisted;
      private long rejected;
      private boolean failed;

      @Override
      public void onNext(VitalSign vitalSign) {
        if (failed) {
          return;
        }
        received++;
        try {
          if (!vitalSign.hasMeasuredAt()) {
            throw new IllegalArgumentException("measured_at is required");
          }
          VitalMeasurementDocument measurement = telemetryMapper.fromProto(vitalSign);
          vitalTelemetryService.ingest(
              measurement.getMetadata().bedId(),
              measurement.getMetadata().patientId(),
              measurement.getType(),
              measurement.getValue(),
              measurement.getUnit(),
              measurement.getMeasuredAt(),
              measurement.getMetadata().deviceId());
          persisted++;
        } catch (IllegalArgumentException exception) {
          rejected++;
        } catch (DataAccessException exception) {
          failed = true;
          responseObserver.onError(unavailable(exception));
        }
      }

      @Override
      public void onError(Throwable throwable) {
        failed = true;
      }

      @Override
      public void onCompleted() {
        if (!failed) {
          responseObserver.onNext(
              com.medgrid.telemetry.v1.IngestSummary.newBuilder()
                  .setReceivedCount(received)
                  .setPersistedCount(persisted)
                  .setRejectedCount(rejected)
                  .build());
          responseObserver.onCompleted();
        }
      }
    };
  }

  private RuntimeException unavailable(DataAccessException exception) {
    return Status.UNAVAILABLE
        .withDescription("Telemetry persistence is unavailable")
        .withCause(exception)
        .asRuntimeException();
  }
}
