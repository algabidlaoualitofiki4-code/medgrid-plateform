package com.medgrid.admission.repository;

import com.medgrid.admission.domain.Patient;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PatientRepository extends JpaRepository<Patient, UUID> {

  Optional<Patient> findByMedicalRecordNumber(String medicalRecordNumber);

  List<Patient> findByLastNameContainingIgnoreCase(String lastName);

  List<Patient> findByLastNameIgnoreCaseAndDateOfBirth(String lastName, LocalDate dateOfBirth);

  boolean existsByMedicalRecordNumber(String medicalRecordNumber);
}
