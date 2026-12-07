package com.medgrid.billing.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medgrid.billing.domain.Invoice;
import com.medgrid.billing.domain.InvoiceLine;
import com.medgrid.billing.domain.OutboxEvent;
import com.medgrid.billing.repository.OutboxEventRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class InvoiceEventRecorderTest {

    @Test
    void recordsAnEventMatchingTheContract() throws Exception {
        OutboxEventRepository outbox = mock(OutboxEventRepository.class);
        InvoiceEventRecorder recorder = new InvoiceEventRecorder(outbox, new ObjectMapper());

        Invoice invoice =
                new Invoice(
                        "FAC-1",
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        "TN-100001",
                        List.of(new InvoiceLine("CONS01", "Consultation", 2, new BigDecimal("50.00"))));
        ReflectionTestUtils.setField(invoice, "id", UUID.randomUUID());
        invoice.applyInsurance(new BigDecimal("80.00"));
        invoice.issue();

        recorder.invoiceIssued(invoice);

        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outbox).save(captor.capture());
        assertThat(captor.getValue().getEventType()).isEqualTo("facture.emise");
        JsonNode json = new ObjectMapper().readTree(captor.getValue().getPayload());
        assertThat(json.get("eventType").asText()).isEqualTo("facture.emise");
        assertThat(json.get("invoiceNumber").asText()).isEqualTo("FAC-1");
        assertThat(json.get("totalAmount").asText()).isEqualTo("100.00");
        assertThat(json.get("insuranceShare").asText()).isEqualTo("80.00");
        assertThat(json.get("patientShare").asText()).isEqualTo("20.00");
        assertThat(json.hasNonNull("eventId")).isTrue();
    }
}