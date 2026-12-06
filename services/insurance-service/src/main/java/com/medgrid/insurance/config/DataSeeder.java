package com.medgrid.insurance.config;

import com.medgrid.insurance.domain.InsurancePolicy;
import com.medgrid.insurance.repository.InsurancePolicyRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class DataSeeder implements CommandLineRunner {

    private final InsurancePolicyRepository policies;

    public DataSeeder(InsurancePolicyRepository policies) {
        this.policies = policies;
    }

    @Override
    public void run(String... args) {
        if (policies.count() > 0) {
            return;
        }
        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.of(2027, 12, 31);
        policies.save(new InsurancePolicy("TN-100001", "MUT-A", new BigDecimal("0.8000"),
                new BigDecimal("2000.00"), BigDecimal.ZERO, from, to, true));
        policies.save(new InsurancePolicy("TN-100002", "MUT-B", new BigDecimal("0.6000"),
                new BigDecimal("500.00"), new BigDecimal("500.00"), from, to, true));
        policies.save(new InsurancePolicy("TN-100003", "MUT-C", new BigDecimal("0.7000"),
                new BigDecimal("1000.00"), BigDecimal.ZERO, from, to, false));
    }
}