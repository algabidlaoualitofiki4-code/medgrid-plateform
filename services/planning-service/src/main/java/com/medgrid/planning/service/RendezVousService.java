package com.medgrid.planning.service;

import com.medgrid.planning.domain.*;
import com.medgrid.planning.exception.*;
import com.medgrid.planning.repository.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Service
public class RendezVousService {

    private final CreneauRepository creneaux;
    private final RendezVousRepository rendezVous;

    public RendezVousService(CreneauRepository creneaux, RendezVousRepository rendezVous) {
        this.creneaux = creneaux;
        this.rendezVous = rendezVous;
    }

    @Transactional
    public RendezVous prendre(UUID creneauId, UUID patientId, String motif) {
        Creneau c = creneaux.findById(creneauId)
                .orElseThrow(() -> new CreneauIntrouvableException(creneauId));
        if (rendezVous.existsByCreneauIdAndStatutNot(creneauId, StatutRendezVous.ANNULE)) {
            throw new CreneauDejaPrisException(creneauId);
        }
        try {
            return rendezVous.saveAndFlush(
                    new RendezVous(creneauId, c.getMedecinId(), patientId, motif));
        } catch (DataIntegrityViolationException e) {
            // deux requêtes simultanées : l'index unique en base tranche
            throw new CreneauDejaPrisException(creneauId);
        }
    }
}