package com.medgrid.billing.repository;

import com.medgrid.billing.domain.Tariff;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TariffRepository extends JpaRepository<Tariff, String> {
    List<Tariff> findByActiveTrueOrderByActCode();
}