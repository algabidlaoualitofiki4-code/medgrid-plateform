package com.medgrid.alert.messaging;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {
    public static final String EXCHANGE = "medgrid.events";
    public static final String QUEUE = "alert.queue";

    @Bean TopicExchange eventsExchange() { return new TopicExchange(EXCHANGE, true, false); }
    @Bean DirectExchange alertDlx() { return new DirectExchange("medgrid.events.dlx", true, false); }
    @Bean Queue alertQueue() {
        return QueueBuilder.durable(QUEUE).deadLetterExchange("medgrid.events.dlx")
                .deadLetterRoutingKey("alert.queue.dlq").build();
    }
    @Bean Queue alertDlq() { return QueueBuilder.durable("alert.queue.dlq").build(); }
    @Bean Binding dlqBinding() { return BindingBuilder.bind(alertDlq()).to(alertDlx()).with("alert.queue.dlq"); }
    @Bean Binding mesureBinding() { return BindingBuilder.bind(alertQueue()).to(eventsExchange()).with("mesure.recue"); }
    @Bean MessageConverter jsonMessageConverter() { return new Jackson2JsonMessageConverter(); }
}