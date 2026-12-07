package com.medgrid.planning.exception;
import java.util.UUID;
public class CreneauDejaPrisException extends RuntimeException {
    public CreneauDejaPrisException(UUID id) { super("Le créneau est déjà réservé : " + id); }
}