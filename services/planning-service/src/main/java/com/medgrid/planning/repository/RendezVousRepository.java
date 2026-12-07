package com.medgrid.planning.repository;

import com.medgrid.planning.domain.RendezVous;
import com.medgrid.planning.domain.StatutRendezVous;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface RendezVousRepository extends JpaRepository<RendezVous, UUID> {
    List<RendezVous> findByPatientIdOrderByCreatedAtDesc(UUID patientId);
    boolean existsByCreneauIdAndStatutNot(UUID creneauId, StatutRendezVous statut);
    boolean existsByCreneauId(UUID creneauId);
}