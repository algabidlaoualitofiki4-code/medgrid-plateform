package com.medgrid.planning.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "rendez_vous")
public class RendezVous {

    @Id
    private UUID id;

    @Column(name = "creneau_id", nullable = false)
    private UUID creneauId;

    @Column(name = "medecin_id", nullable = false)
    private UUID medecinId;

    @Column(name = "patient_id", nullable = false)
    private UUID patientId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutRendezVous statut = StatutRendezVous.PLANIFIE;

    @Column(length = 255)
    private String motif;

    @Column(name = "rappel_envoye", nullable = false)
    private boolean rappelEnvoye = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    @Version
    private Long version;

    protected RendezVous() { }

    public RendezVous(UUID creneauId, UUID medecinId, UUID patientId, String motif) {
        this.id = UUID.randomUUID();
        this.creneauId = creneauId;
        this.medecinId = medecinId;
        this.patientId = patientId;
        this.motif = motif;
    }

    public void annuler() {
        if (statut == StatutRendezVous.HONORE) {
            throw new IllegalStateException("Un rendez-vous honoré ne peut pas être annulé");
        }
        this.statut = StatutRendezVous.ANNULE;
    }

    public void marquerHonore() {
        if (statut != StatutRendezVous.PLANIFIE) {
            throw new IllegalStateException("Seul un rendez-vous planifié peut être honoré");
        }
        this.statut = StatutRendezVous.HONORE;
    }

    public void deplacer(UUID nouveauCreneauId, UUID nouveauMedecinId) {
        if (statut != StatutRendezVous.PLANIFIE) {
            throw new IllegalStateException("Seul un rendez-vous planifié peut être déplacé");
        }
        this.creneauId = nouveauCreneauId;
        this.medecinId = nouveauMedecinId;
        this.rappelEnvoye = false; // le rappel 24 h (EF-15) devra être renvoyé pour la nouvelle date
    }

    public UUID getId() { return id; }
    public UUID getCreneauId() { return creneauId; }
    public UUID getMedecinId() { return medecinId; }
    public UUID getPatientId() { return patientId; }
    public StatutRendezVous getStatut() { return statut; }
    public String getMotif() { return motif; }
    public boolean isRappelEnvoye() { return rappelEnvoye; }
    public void setRappelEnvoye(boolean rappelEnvoye) { this.rappelEnvoye = rappelEnvoye; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public Long getVersion() { return version; }
}