package com.medgrid.billing.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medgrid.billing.domain.OutboxEvent;
import com.medgrid.billing.repository.OutboxEventRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

class OutboxRelayTest {

    private final OutboxEventRepository outbox = mock(OutboxEventRepository.class);
    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);
    private final OutboxRelay relay = new OutboxRelay(outbox, rabbit);

    @Test
    void publishesPendingEventsAndMarksThem() {
        OutboxEvent event = new OutboxEvent("facture.emise", "{\"a\":1}");
        when(outbox.findTop50ByPublishedAtIsNullOrderByCreatedAtAsc()).thenReturn(List.of(event));

        relay.publishPending();

        verify(rabbit).send(eq("billing.events"), eq("facture.emise"), any(Message.class));
        assertThat(event.getPublishedAt()).isNotNull();
    }

    @Test
    void keepsTheEventPendingWhenTheBrokerIsDown() {
        OutboxEvent event = new OutboxEvent("facture.emise", "{\"a\":1}");
        when(outbox.findTop50ByPublishedAtIsNullOrderByCreatedAtAsc()).thenReturn(List.of(event));
        doThrow(new AmqpConnectException(new java.net.ConnectException("down")))
                .when(rabbit)
                .send(any(String.class), any(String.class), any(Message.class));

        relay.publishPending();

        assertThat(event.getPublishedAt()).isNull();
        assertThat(event.getAttempts()).isEqualTo(1);
    }
}