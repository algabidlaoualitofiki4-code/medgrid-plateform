package com.medgrid.planning.domain;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "medecin")
public class Medecin {

    @Id
    private UUID id;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(nullable = false, length = 100)
    private String prenom;

    @Column(nullable = false, length = 100)
    private String specialite;

    @Column(nullable = false)
    private boolean actif = true;

    @Version
    private Long version;

    protected Medecin() { }

    public Medecin(String nom, String prenom, String specialite) {
        this.id = UUID.randomUUID();
        this.nom = nom;
        this.prenom = prenom;
        this.specialite = specialite;
    }

    public void modifier(String nom, String prenom, String specialite) {
        this.nom = nom;
        this.prenom = prenom;
        this.specialite = specialite;
    }

    public UUID getId() { return id; }
    public String getNom() { return nom; }
    public String getPrenom() { return prenom; }
    public String getSpecialite() { return specialite; }
    public boolean isActif() { return actif; }
    public void setActif(boolean actif) { this.actif = actif; }
    public Long getVersion() { return version; }

}