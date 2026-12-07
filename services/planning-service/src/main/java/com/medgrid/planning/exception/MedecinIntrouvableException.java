package com.medgrid.planning.exception;
import java.util.UUID;
public class MedecinIntrouvableException extends RuntimeException {
    public MedecinIntrouvableException(UUID id) { super("Médecin introuvable : " + id); }
}