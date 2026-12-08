package com.medgrid.telemetry.grpc;

import com.medgrid.admission.grpc.BedReservationServiceGrpc;
import com.medgrid.admission.grpc.ReleaseBedRequest;
import com.medgrid.admission.grpc.ReleaseBedResponse;
import com.medgrid.admission.grpc.ReserveBedRequest;
import com.medgrid.admission.grpc.ReserveBedResponse;
import com.medgrid.telemetry.model.document.BedDocument;
import com.medgrid.telemetry.service.BedConflictException;
import com.medgrid.telemetry.service.BedNotFoundException;
import com.medgrid.telemetry.service.BedService;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;
import org.springframework.dao.DataAccessException;

@GrpcService
public class BedReservationCompatibilityGrpcService
    extends BedReservationServiceGrpc.BedReservationServiceImplBase {

  private final BedService bedService;

  public BedReservationCompatibilityGrpcService(BedService bedService) {
    this.bedService = bedService;
  }

  @Override
  public void reserveBed(
      ReserveBedRequest request, StreamObserver<ReserveBedResponse> responseObserver) {
    try {
      BedDocument bed =
          bedService.reserveBed(request.getWard(), request.getAdmissionId(), null, null);
      responseObserver.onNext(
          ReserveBedResponse.newBuilder()
              .setAdmissionId(request.getAdmissionId())
              .setBedNumber(bed.getBedId())
              .setReserved(true)
              .setDegraded(false)
              .setMessage("Bed reserved")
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
  public void releaseBed(
      ReleaseBedRequest request, StreamObserver<ReleaseBedResponse> responseObserver) {
    try {
      BedDocument bed = bedService.releaseBed(request.getBedNumber(), request.getAdmissionId());
      responseObserver.onNext(
          ReleaseBedResponse.newBuilder()
              .setAdmissionId(request.getAdmissionId())
              .setBedNumber(bed.getBedId())
              .setReleased(true)
              .setDegraded(false)
              .setMessage("Bed released for cleaning; reason=" + request.getReason())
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

  private RuntimeException unavailable(DataAccessException exception) {
    return Status.UNAVAILABLE
        .withDescription("Telemetry persistence is unavailable")
        .withCause(exception)
        .asRuntimeException();
  }
}
