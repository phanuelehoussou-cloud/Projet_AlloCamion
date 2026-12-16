package com.allocamion.util;

public class AccesRefuseException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public AccesRefuseException() {
        super("Vous n'avez pas les droits nécessaires pour effectuer cette action.");
    }

    public AccesRefuseException(String message) {
        super(message);
    }
}