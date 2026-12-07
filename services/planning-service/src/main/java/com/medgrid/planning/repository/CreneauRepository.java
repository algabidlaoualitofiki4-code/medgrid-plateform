package com.medgrid.planning.repository;

import com.medgrid.planning.domain.Creneau;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public interface CreneauRepository extends JpaRepository<Creneau, UUID> {

    List<Creneau> findByMedecinIdAndDebutBetweenOrderByDebut(
            UUID medecinId, OffsetDateTime from, OffsetDateTime to);

    @Query("""
        select c from Creneau c
        where c.medecinId = :medecinId
          and c.debut >= :from and c.debut < :to
          and not exists (
            select 1 from RendezVous r
            where r.creneauId = c.id
              and r.statut <> com.medgrid.planning.domain.StatutRendezVous.ANNULE)
        order by c.debut
        """)
    List<Creneau> findLibres(@Param("medecinId") UUID medecinId,
                             @Param("from") OffsetDateTime from,
                             @Param("to") OffsetDateTime to);
}