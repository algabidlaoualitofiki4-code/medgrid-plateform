package com.medgrid.planning.service;

import com.medgrid.planning.domain.*;
import com.medgrid.planning.exception.*;
import com.medgrid.planning.repository.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.OffsetDateTime;
import java.util.UUID;

@Service
public class MedecinService {

    private final MedecinRepository medecins;
    private final CreneauRepository creneaux;
    private final RendezVousRepository rendezVous;

    public MedecinService(MedecinRepository medecins, CreneauRepository creneaux,
                          RendezVousRepository rendezVous) {
        this.medecins = medecins;
        this.creneaux = creneaux;
        this.rendezVous = rendezVous;
    }

    @Transactional
    public Medecin creer(String nom, String prenom, String specialite) {
        return medecins.save(new Medecin(nom, prenom, specialite));
    }

    @Transactional(readOnly = true)
    public Page<Medecin> lister(String specialite, Pageable pageable) {
        if (specialite == null || specialite.isBlank()) {
            return medecins.findByActifTrue(pageable);
        }
        return medecins.findByActifTrueAndSpecialiteContainingIgnoreCase(specialite, pageable);
    }

    @Transactional(readOnly = true)
    public Medecin consulter(UUID id) {
        return trouver(id);
    }

    @Transactional
    public Medecin modifier(UUID id, String nom, String prenom, String specialite) {
        Medecin m = trouver(id);
        m.modifier(nom, prenom, specialite);
        return medecins.save(m);
    }

    /** Suppression logique : le médecin reste en base pour l'historique des rendez-vous. */
    @Transactional
    public void desactiver(UUID id) {
        Medecin m = trouver(id);
        m.setActif(false);
        medecins.save(m);
    }

    @Transactional
    public Creneau ajouterCreneau(UUID medecinId, OffsetDateTime debut, OffsetDateTime fin) {
        Medecin m = trouver(medecinId);
        if (!m.isActif()) {
            throw new DonneesInvalidesException("Le médecin est désactivé");
        }
        if (!fin.isAfter(debut)) {
            throw new DonneesInvalidesException("La fin doit être après le début");
        }
        try {
            // la contrainte EXCLUDE de la V1 refuse tout chevauchement
            return creneaux.saveAndFlush(new Creneau(medecinId, debut, fin));
        } catch (DataIntegrityViolationException e) {
            throw new CreneauChevauchantException();
        }
    }

    @Transactional
    public void supprimerCreneau(UUID creneauId) {
        Creneau c = creneaux.findById(creneauId)
                .orElseThrow(() -> new CreneauIntrouvableException(creneauId));
        if (rendezVous.existsByCreneauId(creneauId)) {
            throw new CreneauDejaPrisException(creneauId);
        }
        creneaux.delete(c);
    }

    private Medecin trouver(UUID id) {
        return medecins.findById(id).orElseThrow(() -> new MedecinIntrouvableException(id));
    }
}