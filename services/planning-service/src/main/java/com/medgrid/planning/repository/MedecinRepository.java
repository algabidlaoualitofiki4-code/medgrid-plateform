package com.medgrid.planning.repository;

import com.medgrid.planning.domain.Medecin;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface MedecinRepository extends JpaRepository<Medecin, UUID> { }