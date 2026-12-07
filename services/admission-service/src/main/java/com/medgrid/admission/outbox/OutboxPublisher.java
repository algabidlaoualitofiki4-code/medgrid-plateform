package com.medgrid.admission.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medgrid.admission.domain.Admission;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Outbox relay: polls unpublished outbox rows every few seconds and publishes them to RabbitMQ.
 * At-least-once delivery — consumers must be idempotent.
 *
 * <p>If publish fails, attempts is incremented and the row stays for the next cycle (the
 * RabbitTemplate triggers retries via its own retry template too).
 */
@Component
public class OutboxPublisher {

  private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
  private static final int BATCH_SIZE = 50;
  private static final int MAX_ATTEMPTS = 10;

  private final OutboxEventRepository outboxRepository;
  private final RabbitTemplate rabbitTemplate;
  private final ObjectMapper objectMapper;
  private final String exchange;

  public OutboxPublisher(
      OutboxEventRepository outboxRepository,
      RabbitTemplate rabbitTemplate,
      ObjectMapper objectMapper,
      @Value("${medgrid.outbox.exchange:admission.events}") String exchange) {
    this.outboxRepository = outboxRepository;
    this.rabbitTemplate = rabbitTemplate;
    this.objectMapper = objectMapper;
    this.exchange = exchange;
  }

  @Scheduled(fixedDelayString = "${medgrid.outbox.poll-interval-ms:3000}")
  @Transactional
  public void publishPending() {
    List<OutboxEvent> pending =
        outboxRepository.findByPublishedAtIsNullOrderByCreatedAtAsc(PageRequest.of(0, BATCH_SIZE));
    if (pending.isEmpty()) {
      return;
    }
    log.debug("Outbox: publishing {} event(s)", pending.size());
    for (OutboxEvent evt : pending) {
      if (evt.getAttempts() >= MAX_ATTEMPTS) {
        log.error(
            "Outbox event {} exceeded max attempts ({}), leaving for manual triage",
            evt.getId(),
            MAX_ATTEMPTS);
        continue;
      }
      try {
        rabbitTemplate.convertAndSend(exchange, evt.getEventType(), evt.getPayload());
        evt.setPublishedAt(Instant.now());
        log.info(
            "Outbox: published {} for aggregate {} (type {})",
            evt.getId(),
            evt.getAggregateId(),
            evt.getEventType());
      } catch (Exception e) {
        evt.incrementAttempts();
        log.warn(
            "Outbox: failed to publish {} (attempt {}): {}",
            evt.getId(),
            evt.getAttempts(),
            e.toString());
      }
    }
    outboxRepository.saveAll(pending);
  }

  /** Helper used by the saga to build the JSON payload. */
  public String toJson(Admission a, String eventType) {
    try {
      var node = objectMapper.createObjectNode();
      node.put("eventId", java.util.UUID.randomUUID().toString());
      node.put("eventType", eventType);
      node.put("admissionId", a.getId().toString());
      node.put("patientId", a.getPatient().getId().toString());
      node.put("status", a.getStatus().name());
      node.put("ward", a.getWard());
      if (a.getBedNumber() != null) {
        node.put("bedNumber", a.getBedNumber());
      }
      if (a.getMutualNumber() != null) {
        node.put("mutualNumber", a.getMutualNumber());
      }
      if (a.getMutualStatus() != null) {
        node.put("mutualStatus", a.getMutualStatus().name());
      }
      node.put("occurredAt", Instant.now().toString());
      return objectMapper.writeValueAsString(node);
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("Failed to serialize outbox payload", e);
    }
  }
}
