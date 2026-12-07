package com.medgrid.admission.grpc;

import com.medgrid.admission.grpc.BedReservationServiceGrpc.BedReservationServiceBlockingStub;
import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import io.grpc.StatusRuntimeException;
import java.util.concurrent.TimeUnit;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * gRPC client to telemetry-service (Member 3) for atomic bed reservation AND compensation release.
 *
 * <p>Wrapped with Resilience4j CircuitBreaker -> Retry -> Bulkhead named "telemetry" plus a hard
 * gRPC deadline per call. Fallbacks return degraded=true so the saga can record the intent and
 * recover asynchronously.
 */
@Component
public class TelemetryGrpcClient {

    private static final Logger log = LoggerFactory.getLogger(TelemetryGrpcClient.class);

    @GrpcClient("telemetry-service")
    private BedReservationServiceBlockingStub bedReservationStub;

    @Value("${medgrid.resilience.telemetry-deadline-ms:3000}")
    private long deadlineMs = 3000L;

    @CircuitBreaker(name = "telemetry", fallbackMethod = "fallbackReserveBed")
    @Retry(name = "telemetry")
    @Bulkhead(name = "telemetry")
    public ReserveBedResponse reserveBed(String admissionId, String ward) {
        log.info("gRPC ReserveBed to telemetry-service for admission {} ward {}", admissionId, ward);
        ReserveBedRequest req =
                ReserveBedRequest.newBuilder().setAdmissionId(admissionId).setWard(ward).build();
        try {
            return bedReservationStub
                    .withDeadlineAfter(deadlineMs, TimeUnit.MILLISECONDS)
                    .reserveBed(req);
        } catch (StatusRuntimeException e) {
            log.warn("gRPC ReserveBed failed: {}", e.getStatus());
            throw e;
        }
    }

    /** PR #6: compensation — release a previously reserved bed. */
    @CircuitBreaker(name = "telemetry", fallbackMethod = "fallbackReleaseBed")
    @Retry(name = "telemetry")
    @Bulkhead(name = "telemetry")
    public ReleaseBedResponse releaseBed(String admissionId, String bedNumber, String reason) {
        log.info(
                "gRPC ReleaseBed to telemetry-service for admission {} bed {} reason {}",
                admissionId,
                bedNumber,
                reason);
        ReleaseBedRequest req =
                ReleaseBedRequest.newBuilder()
                        .setAdmissionId(admissionId)
                        .setBedNumber(bedNumber)
                        .setReason(reason)
                        .build();
        try {
            return bedReservationStub
                    .withDeadlineAfter(deadlineMs, TimeUnit.MILLISECONDS)
                    .releaseBed(req);
        } catch (StatusRuntimeException e) {
            log.warn("gRPC ReleaseBed failed: {}", e.getStatus());
            throw e;
        }
    }

    @SuppressWarnings("unused")
    private ReserveBedResponse fallbackReserveBed(String admissionId, String ward, Throwable t) {
        log.warn(
                "Telemetry unavailable (reserveBed) admission {}: {} - degraded.",
                admissionId,
                t.toString());
        return ReserveBedResponse.newBuilder()
                .setAdmissionId(admissionId)
                .setBedNumber("")
                .setReserved(false)
                .setDegraded(true)
                .setMessage("Telemetry service unavailable: " + t.getClass().getSimpleName())
                .build();
    }

    /**
     * Fallback for releaseBed: telemetry down -> degraded=true. The saga still records the
     * compensation intent in the outbox; the outbox relay will retry delivery (at-least-once) once
     * telemetry recovers.
     */
    @SuppressWarnings("unused")
    private ReleaseBedResponse fallbackReleaseBed(
            String admissionId, String bedNumber, String reason, Throwable t) {
        log.warn(
                "Telemetry unavailable (releaseBed) admission {} bed {}: {} - degraded.",
                admissionId,
                bedNumber,
                t.toString());
        return ReleaseBedResponse.newBuilder()
                .setAdmissionId(admissionId)
                .setBedNumber(bedNumber)
                .setReleased(false)
                .setDegraded(true)
                .setMessage("Telemetry service unavailable (release): " + t.getClass().getSimpleName())
                .build();
    }
}