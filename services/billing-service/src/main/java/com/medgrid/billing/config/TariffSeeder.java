package com.medgrid.billing.config;

import com.medgrid.billing.domain.Tariff;
import com.medgrid.billing.repository.TariffRepository;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class TariffSeeder implements CommandLineRunner {

    private final TariffRepository tariffs;

    public TariffSeeder(TariffRepository tariffs) {
        this.tariffs = tariffs;
    }

    @Override
    public void run(String... args) {
        if (tariffs.count() > 0) {
            return;
        }
        tariffs.saveAll(
                List.of(
                        new Tariff("SEJOUR", "Séjour (par jour)", new BigDecimal("120.00")),
                        new Tariff("CONS01", "Consultation", new BigDecimal("50.00")),
                        new Tariff("CONS02", "Consultation spécialisée", new BigDecimal("100.00")),
                        new Tariff("LAB01", "Analyse de sang", new BigDecimal("30.00")),
                        new Tariff("RADIO01", "Radiographie", new BigDecimal("80.00")),
                        new Tariff("URG01", "Passage aux urgences", new BigDecimal("150.00"))));
    }
}