package com.medgrid.admission.repository;

import com.medgrid.admission.domain.Admission;
import com.medgrid.admission.domain.AdmissionStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AdmissionRepository extends JpaRepository<Admission, UUID> {
  List<Admission> findByPatientId(UUID patientId);

  List<Admission> findByStatus(AdmissionStatus status);

  List<Admission> findByPatientIdAndStatus(UUID patientId, AdmissionStatus status);

  Optional<Admission> findByIdempotencyKey(String idempotencyKey);
}
