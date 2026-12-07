package com.medgrid.planning.exception;
import java.util.UUID;
public class CreneauIntrouvableException extends RuntimeException {
    public CreneauIntrouvableException(UUID id) { super("Créneau introuvable : " + id); }
}