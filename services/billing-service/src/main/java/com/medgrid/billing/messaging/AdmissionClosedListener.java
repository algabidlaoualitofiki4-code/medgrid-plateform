package com.medgrid.billing.messaging;

import com.medgrid.billing.config.RabbitConfig;
import com.medgrid.billing.exception.UnknownActException;
import com.medgrid.billing.service.AdmissionClosedHandler;
import java.io.IOException;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class AdmissionClosedListener {

    private final AdmissionClosedHandler handler;

    public AdmissionClosedListener(AdmissionClosedHandler handler) {
        this.handler = handler;
    }

    @RabbitListener(queues = RabbitConfig.QUEUE)
    public void onMessage(Message message) {
        AdmissionClosedEvent event;
        try {
            event = AdmissionClosedParser.parse(message.getBody());
        } catch (IOException | RuntimeException e) {
            throw new AmqpRejectAndDontRequeueException("Invalid admission.cloturee message", e);
        }
        try {
            handler.handle(event);
        } catch (UnknownActException e) {
            // retrying cannot fix an unknown act code: send to the DLQ for manual triage
            throw new AmqpRejectAndDontRequeueException(e.getMessage(), e);
        }
    }
}
