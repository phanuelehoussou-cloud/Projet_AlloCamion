package com.allocamion.util;

/**
 * Exception lancée lorsqu'une donnée saisie est invalide
 * (champ vide, email incorrect, montant négatif, dates incohérentes...).
 *
 * Elle hérite de RuntimeException : il n'est donc pas obligatoire
 * d'écrire "throws" sur les méthodes qui la traversent.
 */
public class ValidationException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    // Nom du champ fautif (peut être null si l'erreur est générale)
    private final String champ;

    // Constructeur pour une erreur générale
    public ValidationException(String message) {
        super(message);
        this.champ = null;
    }

    // Constructeur pour une erreur liée à un champ précis
    public ValidationException(String champ, String message) {
        super(message);
        this.champ = champ;
    }

    // Getter
    public String getChamp() {
        return champ;
    }
}