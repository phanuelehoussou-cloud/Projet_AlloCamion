package com.allocamion.util;

import java.time.Year;

public final class ReferenceUtil {

    public static final String DEMANDE = "DEM";
    public static final String DEVIS = "DEV";
    public static final String RESERVATION = "RES";
    public static final String PAIEMENT = "PAI";
    public static final String RECLAMATION = "REC";

    private ReferenceUtil() {
    }

    // Exemple : generer("DEV", 2026, 7) -> "DEV-2026-0007"
    public static String generer(String prefixe, int annee, int numero) {
        ValidationUtil.exigerNonVide(prefixe, "prefixe");
        if (numero < 1) {
            throw new ValidationException("numero", "Le numéro de référence doit être supérieur à 0.");
        }
        return String.format("%s-%d-%04d", prefixe, annee, numero);
    }

    // Même chose avec l'année en cours
    public static String generer(String prefixe, int numero) {
        return generer(prefixe, Year.now().getValue(), numero);
    }

    // Exemple : prefixeAnnee("DEV", 2026) -> "DEV-2026-"
    // Utile aux DAO pour chercher la dernière référence : WHERE reference LIKE 'DEV-2026-%'
    public static String prefixeAnnee(String prefixe, int annee) {
        ValidationUtil.exigerNonVide(prefixe, "prefixe");
        return prefixe + "-" + annee + "-";
    }
}