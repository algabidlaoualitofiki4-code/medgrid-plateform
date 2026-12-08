package com.medgrid.alert.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "alerte")
public class Alerte {
    public enum Gravite { INFO, ALERTE, CRITIQUE }
    public enum Statut { OUVERTE, ACQUITTEE, RESOLUE }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String bedId;
    private String patientId;
    private String typeMesure;
    private double valeur;
    private String regle;
    @Enumerated(EnumType.STRING) private Gravite gravite;
    @Enumerated(EnumType.STRING) private Statut statut = Statut.OUVERTE;
    @Column(updatable = false) private OffsetDateTime createdAt = OffsetDateTime.now();
    private OffsetDateTime acquitteeAt;
    private String acquitteePar;
    private OffsetDateTime resolueAt;

    protected Alerte() { }
    public Alerte(String bedId, String patientId, String typeMesure, double valeur, String regle, Gravite g) {
        this.bedId = bedId; this.patientId = patientId; this.typeMesure = typeMesure;
        this.valeur = valeur; this.regle = regle; this.gravite = g;
    }

    public void acquitter(String par) {
        if (statut == Statut.RESOLUE) throw new IllegalStateException("Alerte déjà résolue");
        if (statut == Statut.ACQUITTEE) return;
        statut = Statut.ACQUITTEE; acquitteeAt = OffsetDateTime.now(); acquitteePar = par;
    }
    public void resoudre() {
        if (statut != Statut.RESOLUE) { statut = Statut.RESOLUE; resolueAt = OffsetDateTime.now(); }
    }

    public Long getId() { return id; }
    public String getBedId() { return bedId; }
    public String getPatientId() { return patientId; }
    public String getTypeMesure() { return typeMesure; }
    public double getValeur() { return valeur; }
    public String getRegle() { return regle; }
    public Gravite getGravite() { return gravite; }
    public Statut getStatut() { return statut; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getAcquitteeAt() { return acquitteeAt; }
    public String getAcquitteePar() { return acquitteePar; }
}