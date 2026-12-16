package com.allocamion.util;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

public final class PasswordUtil {

    private static final String ALGORITHME = "PBKDF2WithHmacSHA256";
    private static final int ITERATIONS = 120_000;
    private static final int TAILLE_SEL = 16;     // en octets
    private static final int TAILLE_HASH = 256;   // en bits
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordUtil() {
    }

    // Renvoie "iterations:sel:hash" (Base64), à stocker dans Utilisateur.motDePasse
    public static String hasher(String motDePasse) {
        if (motDePasse == null || motDePasse.isEmpty()) {
            throw new ValidationException("motDePasse", "Le mot de passe ne peut pas être vide.");
        }
        byte[] sel = new byte[TAILLE_SEL];
        RANDOM.nextBytes(sel);
        byte[] hash = deriver(motDePasse.toCharArray(), sel, ITERATIONS);

        return ITERATIONS + ":"
                + Base64.getEncoder().encodeToString(sel) + ":"
                + Base64.getEncoder().encodeToString(hash);
    }

    // Compare le mot de passe saisi au hash stocké en base
    public static boolean verifier(String motDePasse, String hashStocke) {
        if (motDePasse == null || motDePasse.isEmpty() || hashStocke == null) {
            return false;
        }
        String[] parties = hashStocke.split(":");
        if (parties.length != 3) {
            return false;
        }
        try {
            int iterations = Integer.parseInt(parties[0]);
            byte[] sel = Base64.getDecoder().decode(parties[1]);
            byte[] attendu = Base64.getDecoder().decode(parties[2]);
            byte[] calcule = deriver(motDePasse.toCharArray(), sel, iterations);
            return MessageDigest.isEqual(calcule, attendu);
        } catch (IllegalArgumentException e) {
            // hash corrompu (nombre ou Base64 invalide)
            return false;
        }
    }

    // Calcul PBKDF2 commun à hasher et verifier
    private static byte[] deriver(char[] motDePasse, byte[] sel, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(motDePasse, sel, iterations, TAILLE_HASH);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHME);
            return factory.generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Algorithme de hachage indisponible.", e);
        } finally {
            spec.clearPassword();
        }
    }
}