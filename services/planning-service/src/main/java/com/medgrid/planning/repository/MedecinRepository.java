package com.medgrid.planning.repository;

import com.medgrid.planning.domain.Medecin;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface MedecinRepository extends JpaRepository<Medecin, UUID> {
    Page<Medecin> findByActifTrue(Pageable pageable);
    Page<Medecin> findByActifTrueAndSpecialiteContainingIgnoreCase(String specialite, Pageable pageable);
}

