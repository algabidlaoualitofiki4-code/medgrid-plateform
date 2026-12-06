package com.medgrid.admission.grpc;

import com.medgrid.admission.grpc.BedReservationServiceGrpc.BedReservationServiceBlockingStub;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import io.grpc.StatusRuntimeException;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * gRPC client to telemetry-service (Member 3) for atomic bed reservation.
 *
 * <p>Wrapped with a Resilience4j circuit breaker + retry named "telemetry". When the circuit is
 * open or the gRPC call throws, the fallback returns a degraded response so the saga stays in
 * EN_ATTENTE_LIT + HTTP 202 (mode degrade, per spec §3.A step 2).
 */
@Component
public class TelemetryGrpcClient {

  private static final Logger log = LoggerFactory.getLogger(TelemetryGrpcClient.class);

  @GrpcClient("telemetry-service")
  private BedReservationServiceBlockingStub bedReservationStub;

  @CircuitBreaker(name = "telemetry", fallbackMethod = "fallbackReserveBed")
  @Retry(name = "telemetry")
  public ReserveBedResponse reserveBed(String admissionId, String ward) {
    log.info("gRPC ReserveBed to telemetry-service for admission {} ward {}", admissionId, ward);
    ReserveBedRequest req =
        ReserveBedRequest.newBuilder().setAdmissionId(admissionId).setWard(ward).build();
    try {
      return bedReservationStub.reserveBed(req);
    } catch (StatusRuntimeException e) {
      log.warn("gRPC call to telemetry-service failed: {}", e.getStatus());
      throw e; // let retry + circuit breaker handle it
    }
  }

  /**
   * Fallback: telemetry-service unavailable -> degraded=true. The saga keeps the admission in
   * EN_ATTENTE_LIT and answers HTTP 202.
   */
  @SuppressWarnings("unused")
  private ReserveBedResponse fallbackReserveBed(String admissionId, String ward, Throwable t) {
    log.warn(
        "Telemetry service unavailable for admission {} ward {}: {} - degraded mode.",
        admissionId,
        ward,
        t.toString());
    return ReserveBedResponse.newBuilder()
        .setAdmissionId(admissionId)
        .setBedNumber("")
        .setReserved(false)
        .setDegraded(true)
        .setMessage("Telemetry service unavailable: " + t.getClass().getSimpleName())
        .build();
  }
}
