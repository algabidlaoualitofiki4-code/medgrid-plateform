package com.medgrid.alert.repository;

import com.medgrid.alert.domain.Alerte;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;

public interface AlerteRepository extends JpaRepository<Alerte, Long> {
    boolean existsByBedIdAndRegleAndStatutIn(String bedId, String regle, Collection<Alerte.Statut> s);
    boolean existsByBedIdAndRegleAndCreatedAtAfter(String bedId, String regle, OffsetDateTime depuis);
    List<Alerte> findByBedIdAndTypeMesureAndStatutIn(String bedId, String type, Collection<Alerte.Statut> s);
    List<Alerte> findByIdGreaterThanOrderByIdAsc(Long id);
    List<Alerte> findTop100ByOrderByIdDesc();
    List<Alerte> findTop100ByStatutOrderByIdDesc(Alerte.Statut s);
}