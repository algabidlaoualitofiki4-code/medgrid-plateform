package com.medgrid.alert.repository;

import com.medgrid.alert.domain.SeuilPatient;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface SeuilPatientRepository extends JpaRepository<SeuilPatient, Long> {
    Optional<SeuilPatient> findByPatientIdAndTypeMesure(String patientId, String typeMesure);
}