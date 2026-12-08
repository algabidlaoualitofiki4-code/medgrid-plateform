package com.medgrid.audit.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "medgrid.events";
    public static final String QUEUE = "audit.queue";
    private static final String DLX = "medgrid.events.dlx";
    private static final String DLQ = "audit.queue.dlq";

    @Bean TopicExchange eventsExchange() { return new TopicExchange(EXCHANGE, true, false); }
    @Bean DirectExchange deadLetterExchange() { return new DirectExchange(DLX, true, false); }

    @Bean Queue auditQueue() {
        return QueueBuilder.durable(QUEUE)
                .deadLetterExchange(DLX).deadLetterRoutingKey(DLQ).build();
    }
    @Bean Queue auditDlq() { return QueueBuilder.durable(DLQ).build(); }
    @Bean Binding dlqBinding() { return BindingBuilder.bind(auditDlq()).to(deadLetterExchange()).with(DLQ); }

    @Bean Declarables auditBindings() {
        return new Declarables(
                BindingBuilder.bind(auditQueue()).to(eventsExchange()).with("audit.acces"),
                BindingBuilder.bind(auditQueue()).to(eventsExchange()).with("admission.*"),
                BindingBuilder.bind(auditQueue()).to(eventsExchange()).with("alerte.levee"),
                BindingBuilder.bind(auditQueue()).to(eventsExchange()).with("rdv.rappel"),
                BindingBuilder.bind(auditQueue()).to(eventsExchange()).with("facture.emise"));
    }

    @Bean MessageConverter jsonMessageConverter() { return new Jackson2JsonMessageConverter(); }
}