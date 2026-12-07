package com.medgrid.admission.outbox;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;

/**
 * Outbox row. Written in the SAME transaction as the admission state change, so the event is never
 * lost even if the service crashes mid-saga.
 *
 * <p>A scheduled relay (OutboxPublisher) polls unpublished rows and publishes them to RabbitMQ. On
 * success published_at is set; on failure attempts is incremented and the row stays for retry.
 */
@Entity
@Table(name = "outbox_events")
public class OutboxEvent {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "aggregate_id", nullable = false)
  private UUID aggregateId;

  @Column(name = "aggregate_type", nullable = false, length = 50)
  private String aggregateType;

  @Column(name = "event_type", nullable = false, length = 60)
  private String eventType;

  @Column(nullable = false, columnDefinition = "TEXT")
  private String payload;

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "published_at")
  private Instant publishedAt;

  @Column(nullable = false)
  private int attempts = 0;

  // required by JPA
  public OutboxEvent() {}

  public OutboxEvent(UUID aggregateId, String aggregateType, String eventType, String payload) {
    this.aggregateId = aggregateId;
    this.aggregateType = aggregateType;
    this.eventType = eventType;
    this.payload = payload;
  }

  public UUID getId() {
    return id;
  }

  public UUID getAggregateId() {
    return aggregateId;
  }

  public String getAggregateType() {
    return aggregateType;
  }

  public String getEventType() {
    return eventType;
  }

  public String getPayload() {
    return payload;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getPublishedAt() {
    return publishedAt;
  }

  public void setPublishedAt(Instant publishedAt) {
    this.publishedAt = publishedAt;
  }

  public int getAttempts() {
    return attempts;
  }

  public void incrementAttempts() {
    this.attempts++;
  }
}
