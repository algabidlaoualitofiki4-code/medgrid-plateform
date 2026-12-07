package com.medgrid.billing.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {
    public static final String BILLING_EXCHANGE = "billing.events";
    public static final String ADMISSION_EXCHANGE = "admission.events";
    public static final String ROUTING_KEY = "admission.cloturee";
    public static final String QUEUE = "billing.admission.cloturee";
    public static final String DLX = "billing.dlx";
    public static final String DLQ = "billing.admission.cloturee.dlq";

    // Same declaration as admission-service (topic, durable, not auto-delete)
    @Bean
    public TopicExchange admissionExchange() {
        return new TopicExchange(ADMISSION_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange billingDeadLetterExchange() {
        return new DirectExchange(DLX, true, false);
    }

    @Bean
    public Queue admissionClosedQueue() {
        return QueueBuilder.durable(QUEUE).deadLetterExchange(DLX).deadLetterRoutingKey(DLQ).build();
    }

    @Bean
    public Queue admissionClosedDeadLetterQueue() {
        return QueueBuilder.durable(DLQ).build();
    }

    @Bean
    public Binding admissionClosedBinding() {
        return BindingBuilder.bind(admissionClosedQueue()).to(admissionExchange()).with(ROUTING_KEY);
    }

    @Bean
    public Binding deadLetterBinding() {
        return BindingBuilder.bind(admissionClosedDeadLetterQueue())
                .to(billingDeadLetterExchange())
                .with(DLQ);
    }
    @Bean
    public TopicExchange billingExchange() {
        return new TopicExchange(BILLING_EXCHANGE, true, false);
    }
}