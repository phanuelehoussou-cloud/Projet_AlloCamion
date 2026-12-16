package com.allocamion.util;

import java.time.LocalDateTime;
import java.util.regex.Pattern;

public final class ValidationUtil {

    private static final Pattern EMAIL =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private static final Pattern TELEPHONE =
            Pattern.compile("\\d{10}");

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
}