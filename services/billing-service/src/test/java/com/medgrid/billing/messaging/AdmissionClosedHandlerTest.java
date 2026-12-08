package com.medgrid.billing.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medgrid.billing.domain.Invoice;
import com.medgrid.billing.domain.InvoiceLine;
import com.medgrid.billing.domain.ProcessedEvent;
import com.medgrid.billing.messaging.AdmissionClosedEvent;
import com.medgrid.billing.repository.InvoiceRepository;
import com.medgrid.billing.repository.ProcessedEventRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AdmissionClosedHandlerTest {

    private static final UUID EVENT = UUID.randomUUID();
    private static final UUID ADMISSION = UUID.randomUUID();

    private final ProcessedEventRepository processed = mock(ProcessedEventRepository.class);
    private final InvoiceRepository invoices = mock(InvoiceRepository.class);
    private final TariffService tariffs = mock(TariffService.class);
    private final AdmissionClosedHandler handler =
            new AdmissionClosedHandler(processed, invoices, tariffs);

    private AdmissionClosedEvent event() {
        return new AdmissionClosedEvent(
                EVENT,
                ADMISSION,
                UUID.randomUUID(),
                "TN-100001",
                "CLM-1",
                Instant.now(),
                List.of(new AdmissionClosedEvent.Line("SEJOUR", "Séjour", 3)));
    }

    @Test
    void createsInvoiceFromEvent() {
        when(processed.existsById(EVENT)).thenReturn(false);
        when(invoices.findByAdmissionId(ADMISSION)).thenReturn(Optional.empty());
        when(tariffs.price(any()))
                .thenReturn(List.of(new InvoiceLine("SEJOUR", "Séjour", 3, new BigDecimal("120.00"))));

        boolean created = handler.handle(event());

        assertThat(created).isTrue();
        ArgumentCaptor<Invoice> captor = ArgumentCaptor.forClass(Invoice.class);
        verify(invoices).save(captor.capture());
        assertThat(captor.getValue().getTotalAmount()).isEqualByComparingTo("360.00");
        assertThat(captor.getValue().getClaimNumber()).isEqualTo("CLM-1");
        verify(processed).saveAndFlush(any(ProcessedEvent.class));
    }

    @Test
    void duplicateEventIsIgnored() {
        when(processed.existsById(EVENT)).thenReturn(true);

        boolean created = handler.handle(event());

        assertThat(created).isFalse();
        verify(invoices, never()).save(any());
        verify(tariffs, never()).price(any());
    }

    @Test
    void alreadyInvoicedAdmissionIsNotBilledTwice() {
        when(processed.existsById(EVENT)).thenReturn(false);
        when(invoices.findByAdmissionId(ADMISSION)).thenReturn(Optional.of(mock(Invoice.class)));

        boolean created = handler.handle(event());

        assertThat(created).isFalse();
        verify(invoices, never()).save(any());
        verify(processed).saveAndFlush(any(ProcessedEvent.class));
    }
}