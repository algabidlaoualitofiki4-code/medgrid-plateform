package com.medgrid.billing.messaging;

import com.medgrid.billing.config.RabbitConfig;
import com.medgrid.billing.domain.OutboxEvent;
import com.medgrid.billing.repository.OutboxEventRepository;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Publishes pending outbox events to RabbitMQ, oldest first. */
@Component
@ConditionalOnProperty(
        name = "medgrid.outbox.relay.enabled",
        havingValue = "true",
        matchIfMissing = true)
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxEventRepository outbox;
    private final RabbitTemplate rabbitTemplate;

    public OutboxRelay(OutboxEventRepository outbox, RabbitTemplate rabbitTemplate) {
        this.outbox = outbox;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Scheduled(fixedDelayString = "${medgrid.outbox.poll-interval-ms:3000}")
    @Transactional
    public void publishPending() {
        for (OutboxEvent event : outbox.findTop50ByPublishedAtIsNullOrderByCreatedAtAsc()) {
            try {
                Message message =
                        MessageBuilder.withBody(event.getPayload().getBytes(StandardCharsets.UTF_8))
                                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                                .setContentEncoding("UTF-8")
                                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                                .build();
                rabbitTemplate.send(RabbitConfig.BILLING_EXCHANGE, event.getEventType(), message);
                event.markPublished();
            } catch (AmqpException e) {
                event.incrementAttempts();
                log.warn("Outbox publish failed for {} (attempt {}): {}", event.getId(), event.getAttempts(), e.toString());
                break; // broker probably down: stop this round and keep the order
            }
        }
    }
}