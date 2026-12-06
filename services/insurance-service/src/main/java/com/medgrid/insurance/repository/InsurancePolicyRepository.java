package com.medgrid.insurance.repository;

import com.medgrid.insurance.domain.InsurancePolicy;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InsurancePolicyRepository extends JpaRepository<InsurancePolicy, Long> {

    Optional<InsurancePolicy> findByInsuredNumber(String insuredNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from InsurancePolicy p where p.insuredNumber = :n")
    Optional<InsurancePolicy> findForUpdate(@Param("n") String insuredNumber);
}