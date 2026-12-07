package com.medgrid.planning.repository;

import com.medgrid.planning.domain.Creneau;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public interface CreneauRepository extends JpaRepository<Creneau, UUID> {
    List<Creneau> findByMedecinIdAndDebutBetweenOrderByDebut(
            UUID medecinId, OffsetDateTime from, OffsetDateTime to);
}