package com.medgrid.billing.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.medgrid.billing.domain.InvoiceLine;
import com.medgrid.billing.domain.Tariff;
import com.medgrid.billing.exception.UnknownActException;
import com.medgrid.billing.repository.TariffRepository;
import com.medgrid.billing.service.TariffService.ActLine;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class TariffServiceTest {

    private final TariffRepository repo = mock(TariffRepository.class);
    private final TariffService service = new TariffService(repo);

    @Test
    void pricesActsWithBillingTariffs() {
        when(repo.findAllById(List.of("SEJOUR", "LAB01")))
                .thenReturn(
                        List.of(
                                new Tariff("SEJOUR", "Séjour", new BigDecimal("120.00")),
                                new Tariff("LAB01", "Analyse", new BigDecimal("30.00"))));

        List<InvoiceLine> lines = service.price(List.of(new ActLine("SEJOUR", 3), new ActLine("LAB01", 1)));

        assertThat(lines).hasSize(2);
        assertThat(lines.get(0).total()).isEqualByComparingTo("360.00");
        assertThat(lines.get(1).unitPrice()).isEqualByComparingTo("30.00");
    }

    @Test
    void unknownActIsRejected() {
        when(repo.findAllById(List.of("NOPE"))).thenReturn(List.of());

        assertThatThrownBy(() -> service.price(List.of(new ActLine("NOPE", 1))))
                .isInstanceOf(UnknownActException.class)
                .hasMessageContaining("NOPE");
    }
}