package com.medgrid.admission.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ topology for admission events. Exchange + a per-event-type queue so downstream consumers
 * (audit-service, billing-service) can subscribe.
 */
@Configuration
public class RabbitConfig {

  @Bean
  public TopicExchange admissionExchange(
      @Value("${medgrid.outbox.exchange:admission.events}") String name) {
    return new TopicExchange(name, true, false);
  }

  @Bean
  public Queue admissionConfirmedQueue() {
    return QueueBuilder.durable("admission.confirmed.queue").build();
  }

  @Bean
  public Queue admissionRejectedQueue() {
    return QueueBuilder.durable("admission.rejected.queue").build();
  }

  @Bean
  public Queue admissionBedReleasedQueue() {
    return QueueBuilder.durable("admission.bed.released.queue").build();
  }

  @Bean
  public Binding confirmedBinding(TopicExchange ex, Queue admissionConfirmedQueue) {
    return BindingBuilder.bind(admissionConfirmedQueue).to(ex).with("admission.confirmed");
  }

  @Bean
  public Binding rejectedBinding(TopicExchange ex, Queue admissionRejectedQueue) {
    return BindingBuilder.bind(admissionRejectedQueue).to(ex).with("admission.rejected");
  }

  @Bean
  public Binding bedReleasedBinding(TopicExchange ex, Queue admissionBedReleasedQueue) {
    return BindingBuilder.bind(admissionBedReleasedQueue).to(ex).with("admission.bed_released");
  }

  @Bean
  public MessageConverter jsonMessageConverter() {
    return new Jackson2JsonMessageConverter();
  }
}
