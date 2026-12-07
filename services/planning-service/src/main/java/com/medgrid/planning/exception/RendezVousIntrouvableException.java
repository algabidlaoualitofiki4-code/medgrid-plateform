package com.medgrid.planning.exception;
import java.util.UUID;
public class RendezVousIntrouvableException extends RuntimeException {
    public RendezVousIntrouvableException(UUID id) { super("Rendez-vous introuvable : " + id); }
}