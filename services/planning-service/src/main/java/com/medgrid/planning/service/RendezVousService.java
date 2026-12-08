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
            throw new CreneauDejaPrisException(creneauId);
        }
    }

    @Transactional(readOnly = true)
    public RendezVous consulter(UUID id) {
        return trouver(id);
    }

    @Transactional
    public RendezVous annuler(UUID id) {
        RendezVous r = trouver(id);
        try {
            r.annuler();
        } catch (IllegalStateException e) {
            throw new StatutIncompatibleException(e.getMessage());
        }
        return rendezVous.saveAndFlush(r);
    }

    @Transactional
    public RendezVous deplacer(UUID id, UUID nouveauCreneauId) {
        RendezVous r = trouver(id);
        if (r.getCreneauId().equals(nouveauCreneauId)) {
            return r; // rien à faire
        }
        Creneau cible = creneaux.findById(nouveauCreneauId)
                .orElseThrow(() -> new CreneauIntrouvableException(nouveauCreneauId));
        if (rendezVous.existsByCreneauIdAndStatutNot(nouveauCreneauId, StatutRendezVous.ANNULE)) {
            throw new CreneauDejaPrisException(nouveauCreneauId);
        }
        try {
            r.deplacer(cible.getId(), cible.getMedecinId());
        } catch (IllegalStateException e) {
            throw new StatutIncompatibleException(e.getMessage());
        }
        try {
            return rendezVous.saveAndFlush(r);
        } catch (DataIntegrityViolationException e) {
            throw new CreneauDejaPrisException(nouveauCreneauId);
        }
    }

    private RendezVous trouver(UUID id) {
        return rendezVous.findById(id).orElseThrow(() -> new RendezVousIntrouvableException(id));
    }
}