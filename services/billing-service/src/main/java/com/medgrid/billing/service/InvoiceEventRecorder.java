package com.medgrid.billing.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.medgrid.billing.domain.Invoice;
import com.medgrid.billing.domain.OutboxEvent;
import com.medgrid.billing.repository.OutboxEventRepository;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Records domain events in the outbox, inside the caller's transaction. */
@Component
public class InvoiceEventRecorder {

    public static final String INVOICE_ISSUED = "facture.emise";

    private final OutboxEventRepository outbox;
    private final ObjectMapper mapper;

    public InvoiceEventRecorder(OutboxEventRepository outbox, ObjectMapper mapper) {
        this.outbox = outbox;
        this.mapper = mapper;
    }

    public void invoiceIssued(Invoice invoice) {
        ObjectNode node = mapper.createObjectNode();
        node.put("eventId", UUID.randomUUID().toString());
        node.put("eventType", INVOICE_ISSUED);
        node.put("occurredAt", Instant.now().toString());
        node.put("invoiceId", String.valueOf(invoice.getId()));
        node.put("invoiceNumber", invoice.getInvoiceNumber());
        node.put("admissionId", invoice.getAdmissionId().toString());
        node.put("patientId", invoice.getPatientId().toString());
        node.put("totalAmount", invoice.getTotalAmount().toPlainString());
        node.put("insuranceShare", invoice.getInsuranceShare().toPlainString());
        node.put("patientShare", invoice.getPatientShare().toPlainString());
        try {
            outbox.save(new OutboxEvent(INVOICE_ISSUED, mapper.writeValueAsString(node)));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize " + INVOICE_ISSUED, e);
        }
    }
}