package com.medgrid.admission.soap;

import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.stereotype.Component;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.transport.http.HttpUrlConnectionMessageSender;

// ⚠️ ATTENTION : Les imports ci-dessous vont peut-être apparaître en rouge.
// On réglera ça juste après.
import com.medgrid.insurance.v1.RequestPreApprovalRequest;
import com.medgrid.insurance.v1.RequestPreApprovalResponse;

@Component
public class InsuranceClient {

  private static final Logger log = LoggerFactory.getLogger(InsuranceClient.class);

  private final WebServiceTemplate webServiceTemplate;
  private final String defaultUri;

  public InsuranceClient(
          @Value("${insurance.service.default-uri:http://localhost:8084/ws/insurance}")
          String defaultUri,
          @Value("${medgrid.resilience.insurance-connect-timeout-ms:3000}") long connectTimeoutMs,
          @Value("${medgrid.resilience.insurance-read-timeout-ms:4000}") long readTimeoutMs) {
    this.defaultUri = defaultUri;
    Jaxb2Marshaller marshaller = new Jaxb2Marshaller();

    // On remplace les anciens placeholders par les vraies classes du XSD
    marshaller.setClassesToBeBound(RequestPreApprovalRequest.class, RequestPreApprovalResponse.class);

    try {
      marshaller.afterPropertiesSet();
    } catch (Exception e) {
      throw new IllegalStateException("Failed to init JAXB marshaller for SOAP client", e);
    }
    HttpUrlConnectionMessageSender messageSender = new HttpUrlConnectionMessageSender();
    messageSender.setConnectionTimeout(Duration.ofMillis(connectTimeoutMs));
    messageSender.setReadTimeout(Duration.ofMillis(readTimeoutMs));

    this.webServiceTemplate = new WebServiceTemplate(marshaller);
    this.webServiceTemplate.setDefaultUri(defaultUri);
    this.webServiceTemplate.setMessageSender(messageSender);
  }

  /**
   * Appelle l'opération RequestPreApproval de l'assurance.
   */
  @CircuitBreaker(name = "insurance", fallbackMethod = "fallbackPreApproval")
  @Retry(name = "insurance")
  @Bulkhead(name = "insurance")
  public RequestPreApprovalResponse requestPreApproval(RequestPreApprovalRequest request) {
    log.info(
            "Calling insurance-service SOAP RequestPreApproval at {} for insuredNumber {}",
            defaultUri,
            request.getInsuredNumber());

    Object result = webServiceTemplate.marshalSendAndReceive(request);

    if (result instanceof RequestPreApprovalResponse resp) {
      return resp;
    }
    throw new IllegalStateException(
            "Unexpected SOAP response type: " + (result == null ? "null" : result.getClass()));
  }

  /**
   * Fallback : si l'assurance est injoignable, on renvoie une réponse vide (sans claimNumber).
   */
  @SuppressWarnings("unused")
  private RequestPreApprovalResponse fallbackPreApproval(RequestPreApprovalRequest request, Throwable t) {
    log.warn(
            "Insurance service unavailable for insuredNumber {}: {} — returning fallback.",
            request.getInsuredNumber(),
            t.toString());

    RequestPreApprovalResponse r = new RequestPreApprovalResponse();
    // On ne peut pas générer de claimNumber, on le laisse null
    r.setClaimNumber(null);
    // On met un montant couvert à 0 par défaut en cas d'erreur
    r.setCoveredAmount(java.math.BigDecimal.ZERO);
    return r;
  }
}