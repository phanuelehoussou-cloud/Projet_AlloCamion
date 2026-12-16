package com.allocamion.util;

import java.time.LocalDateTime;
import java.util.regex.Pattern;

public final class ValidationUtil {

    private static final Pattern EMAIL =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private static final Pattern TELEPHONE =
            Pattern.compile("\\d{10}");

    private static final Pattern IMMATRICULATION =
            Pattern.compile("^[A-Za-z0-9 -]{4,15}$");

    private static final int LONGUEUR_MIN_MOT_DE_PASSE = 8;

    private ValidationUtil() {
    }

    public static void exigerNonVide(String valeur, String nomChamp) {
        if (valeur == null || valeur.trim().isEmpty()) {
            throw new ValidationException(nomChamp, "Le champ " + nomChamp + " est obligatoire.");
        }
    }

    public static void exigerEmail(String email) {
        exigerNonVide(email, "email");
        String propre = email.trim();
        if (!EMAIL.matcher(propre).matches()) {
            throw new ValidationException("email", "Adresse email invalide.");
        }
    }

    public static void exigerTelephone(String telephone) {
        exigerNonVide(telephone, "telephone");
        String clean = telephone.replaceAll("[\\s.-]", "");

        if (clean.startsWith("+225")) {
            clean = clean.substring(4);
        } else if (clean.startsWith("00225")) {
            clean = clean.substring(5);
        }

        if (!TELEPHONE.matcher(clean).matches()) {
            throw new ValidationException("telephone", "Numéro de téléphone invalide.");
        }
    }

    public static void exigerMontantPositif(double montant, String nomChamp) {
        if (montant <= 0) {
            throw new ValidationException(nomChamp,
                    "Le champ " + nomChamp + " doit être strictement positif.");
        }
    }

    public static void exigerMontantNonNegatif(double montant, String nomChamp) {
        if (montant < 0) {
            throw new ValidationException(nomChamp,
                    "Le champ " + nomChamp + " ne peut pas être négatif.");
        }
    }

    public static void exigerDateApres(LocalDateTime debut, LocalDateTime fin) {
        if (debut == null || fin == null) {
            throw new ValidationException("Les dates de début et de fin sont obligatoires.");
        }
        if (!fin.isAfter(debut)) {
            throw new ValidationException("La date de fin doit être postérieure à la date de début.");
        }
    }

    public static void exigerNonNull(Object valeur, String nomChamp) {
        if (valeur == null) {
            throw new ValidationException(nomChamp, "Le champ " + nomChamp + " est obligatoire.");
        }
    }

    public static void exigerIdValide(int id, String nomChamp) {
        if (id <= 0) {
            throw new ValidationException(nomChamp, "Le champ " + nomChamp + " est invalide.");
        }
    }

    public static void exigerLongueurMax(String valeur, int max, String nomChamp) {
        if (valeur != null && valeur.length() > max) {
            throw new ValidationException(nomChamp,
                    "Le champ " + nomChamp + " ne doit pas dépasser " + max + " caractères.");
        }
    }

    public static void exigerImmatriculation(String immatriculation) {
        exigerNonVide(immatriculation, "immatriculation");
        if (!IMMATRICULATION.matcher(immatriculation.trim()).matches()) {
            throw new ValidationException("immatriculation", "Immatriculation invalide.");
        }
    }

    public static void exigerMotDePasseValide(String motDePasse) {
        exigerNonVide(motDePasse, "motDePasse");
        if (motDePasse.length() < LONGUEUR_MIN_MOT_DE_PASSE) {
            throw new ValidationException("motDePasse",
                    "Le mot de passe doit contenir au moins " + LONGUEUR_MIN_MOT_DE_PASSE + " caractères.");
        }
    }
}