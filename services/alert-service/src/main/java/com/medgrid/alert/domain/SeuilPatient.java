package com.medgrid.alert.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "seuil_patient")
public class SeuilPatient {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String patientId;
    private String typeMesure;
    private Double minValeur;
    private Double maxValeur;

    protected SeuilPatient() { }
    public SeuilPatient(String patientId, String typeMesure) { this.patientId = patientId; this.typeMesure = typeMesure; }
    public void definir(Double min, Double max) { this.minValeur = min; this.maxValeur = max; }
    public Double getMinValeur() { return minValeur; }
    public Double getMaxValeur() { return maxValeur; }
}