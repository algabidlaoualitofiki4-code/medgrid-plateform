package com.medgrid.planning.exception;
public class CreneauChevauchantException extends RuntimeException {
    public CreneauChevauchantException() { super("Ce créneau chevauche un créneau existant du médecin"); }
}