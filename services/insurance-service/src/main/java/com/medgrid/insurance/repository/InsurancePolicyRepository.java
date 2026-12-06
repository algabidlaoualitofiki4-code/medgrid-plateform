package com.medgrid.insurance.repository;

import com.medgrid.insurance.domain.InsurancePolicy;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InsurancePolicyRepository extends JpaRepository<InsurancePolicy, Long> {
    Optional<InsurancePolicy> findByInsuredNumber(String insuredNumber);
}