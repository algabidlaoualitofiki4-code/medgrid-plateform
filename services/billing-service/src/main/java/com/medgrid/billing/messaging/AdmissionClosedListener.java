package com.medgrid.billing.messaging;

import com.medgrid.billing.config.RabbitConfig;
import com.medgrid.billing.exception.UnknownActException;
import com.medgrid.billing.repository.InvoiceRepository;
import com.medgrid.billing.service.AdmissionClosedHandler;
import com.medgrid.billing.service.InvoiceFinalizationService;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class AdmissionClosedListener {

    private static final Logger log = LoggerFactory.getLogger(AdmissionClosedListener.class);

    private final AdmissionClosedHandler handler;
    private final InvoiceRepository invoices;
    private final InvoiceFinalizationService finalization;

    public AdmissionClosedListener(
            AdmissionClosedHandler handler,
            InvoiceRepository invoices,
            InvoiceFinalizationService finalization) {
        this.handler = handler;
        this.invoices = invoices;
        this.finalization = finalization;
    }

    @RabbitListener(queues = RabbitConfig.QUEUE)
    public void onMessage(Message message) {
        AdmissionClosedEvent event;
        try {
            event = AdmissionClosedParser.parse(message.getBody());
        } catch (IOException | RuntimeException e) {
            throw new AmqpRejectAndDontRequeueException("Invalid admission.cloturee message", e);
        }

        boolean created;
        try {
            created = handler.handle(event);
        } catch (UnknownActException e) {
            // retrying cannot fix an unknown act code: send to the DLQ for manual triage
            throw new AmqpRejectAndDontRequeueException(e.getMessage(), e);
        }

        if (created) {
            // after the invoice is committed; if this fails, the Quartz job picks it up later
            invoices
                    .findByAdmissionId(event.admissionId())
                    .ifPresent(
                            invoice -> {
                                try {
                                    finalization.finalizeInvoice(invoice.getId());
                                } catch (RuntimeException e) {
                                    log.warn("Finalization of {} deferred: {}", invoice.getInvoiceNumber(), e.toString());
                                }
                            });
        }
    }
}