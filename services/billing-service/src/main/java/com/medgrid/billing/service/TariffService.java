package com.medgrid.billing.service;

import com.medgrid.billing.domain.InvoiceLine;
import com.medgrid.billing.domain.Tariff;
import com.medgrid.billing.dto.FactureDtos.TariffResponse;
import com.medgrid.billing.exception.UnknownActException;
import com.medgrid.billing.repository.TariffRepository;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TariffService {

    /** An act as received from admission: a code and a quantity, never a price. */
    public record ActLine(String actCode, int quantity) {}

    private final TariffRepository tariffs;

    public TariffService(TariffRepository tariffs) {
        this.tariffs = tariffs;
    }

    @Transactional(readOnly = true)
    public List<TariffResponse> list() {
        return tariffs.findByActiveTrueOrderByActCode().stream()
                .map(t -> new TariffResponse(t.getActCode(), t.getLabel(), t.getUnitPrice()))
                .toList();
    }

    /** Prices the acts with billing's own tariffs. Fails if any code is unknown or inactive. */
    @Transactional(readOnly = true)
    public List<InvoiceLine> price(List<ActLine> acts) {
        List<String> codes = acts.stream().map(ActLine::actCode).distinct().toList();
        Map<String, Tariff> byCode =
                tariffs.findAllById(codes).stream()
                        .filter(Tariff::isActive)
                        .collect(Collectors.toMap(Tariff::getActCode, t -> t));

        List<String> unknown = codes.stream().filter(c -> !byCode.containsKey(c)).toList();
        if (!unknown.isEmpty()) {
            throw new UnknownActException(unknown);
        }
        return acts.stream()
                .map(
                        a -> {
                            Tariff t = byCode.get(a.actCode());
                            return new InvoiceLine(t.getActCode(), t.getLabel(), a.quantity(), t.getUnitPrice());
                        })
                .toList();
    }
}