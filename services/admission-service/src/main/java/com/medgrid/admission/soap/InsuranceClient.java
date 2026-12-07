package com.medgrid.admission.soap;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.stereotype.Component;
import org.springframework.ws.client.core.WebServiceTemplate;

/**
 * SOAP client to insurance-service (Member 4).
 *
 * <p>Wrapped with a Resilience4j circuit breaker + retry named "insurance". When the circuit is
 * open or the call throws, the fallback returns a PENDING response, which the saga translates into
 * HTTP 202 + the EN_ATTENTE_MUTUELLE badge (degraded mode, per spec §3.A step 3).
 */
@Component
public class InsuranceClient {

  private static final Logger log = LoggerFactory.getLogger(InsuranceClient.class);

  private final WebServiceTemplate webServiceTemplate;
  private final String defaultUri;

  public InsuranceClient(
      @Value("${insurance.service.default-uri:http://localhost:8084/ws/insurance}")
          String defaultUri) {
    this.defaultUri = defaultUri;
    Jaxb2Marshaller marshaller = new Jaxb2Marshaller();
    marshaller.setClassesToBeBound(InsuranceCheckRequest.class, InsuranceCheckResponse.class);
    // Spring Boot 3 / JAXB does not strictly require contextPath; set packages too for safety.
    marshaller.setPackagesToScan("com.medgrid.admission.soap");
    try {
      marshaller.afterPropertiesSet();
    } catch (Exception e) {
      throw new IllegalStateException("Failed to init JAXB marshaller for SOAP client", e);
    }
    this.webServiceTemplate = new WebServiceTemplate(marshaller);
    this.webServiceTemplate.setDefaultUri(defaultUri);
  }

  /**
   * Verifies insurance coverage for an admission. Falls back to PENDING when the insurance service
   * is unavailable (circuit open / network error).
   */
  @CircuitBreaker(name = "insurance", fallbackMethod = "fallbackCheck")
  @Retry(name = "insurance")
  public InsuranceCheckResponse checkCoverage(InsuranceCheckRequest request) {
    log.info(
        "Calling insurance-service SOAP at {} for admission {}",
        defaultUri,
        request.getAdmissionId());
    Object result = webServiceTemplate.marshalSendAndReceive(request);
    if (result instanceof InsuranceCheckResponse resp) {
      return resp;
    }
    throw new IllegalStateException(
        "Unexpected SOAP response type: " + (result == null ? "null" : result.getClass()));
  }

  /**
   * Fallback: insurance service unavailable. Returns PENDING so the saga keeps the admission in
   * EN_ATTENTE_MUTUELLE and answers HTTP 202.
   */
  @SuppressWarnings("unused")
  private InsuranceCheckResponse fallbackCheck(InsuranceCheckRequest request, Throwable t) {
    log.warn(
        "Insurance service unavailable for admission {}: {} — returning PENDING (degraded).",
        request.getAdmissionId(),
        t.toString());
    InsuranceCheckResponse r = new InsuranceCheckResponse();
    r.setAdmissionId(request.getAdmissionId());
    r.setStatus("PENDING");
    r.setMessage(
        "Insurance service unavailable: " + t.getClass().getSimpleName() + " at " + Instant.now());
    return r;
  }
}
