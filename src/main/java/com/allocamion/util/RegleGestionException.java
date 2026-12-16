package com.allocamion.util;

public class RegleGestionException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final CodeRegle codeRegle;

    public enum CodeRegle {

        RG01("Chaque client doit posséder un identifiant unique."),
        RG02("Chaque demande de déménagement doit être associée à un client existant."),
        RG03("Une demande doit comporter une adresse de départ et une adresse d'arrivée."),
        RG04("Une réservation ne peut être confirmée sans demande correspondante."),
        RG05("Un véhicule indisponible ne peut pas être affecté à une nouvelle prestation."),
        RG06("Un véhicule ne peut pas être affecté à deux prestations incompatibles dans le temps."),
        RG07("Un manutentionnaire ne peut pas être affecté à deux prestations simultanées."),
        RG08("Chaque devis doit posséder une référence unique."),
        RG09("Le montant total d'un devis doit correspondre à la somme de ses différents éléments."),
        RG10("Chaque paiement doit être associé à une réservation ou une prestation."),
        RG11("Une prestation terminée ne peut pas être considérée comme en cours."),
        RG12("Seuls les utilisateurs autorisés peuvent accéder aux fonctionnalités correspondant à leurs rôles."),
        RG13("Toute suppression de données sensibles doit être contrôlée."),
        RG14("Les informations financières doivent être protégées contre les modifications non autorisées.");

        private final String libelle;

        CodeRegle(String libelle) {
            this.libelle = libelle;
        }

        public String getLibelle() {
            return libelle;
        }
    }

    public RegleGestionException(CodeRegle codeRegle) {
        super(codeRegle.getLibelle());
        this.codeRegle = codeRegle;
    }

    public RegleGestionException(CodeRegle codeRegle, String message) {
        super(message);
        this.codeRegle = codeRegle;
    }

    public CodeRegle getCodeRegle() {
        return codeRegle;
    }

}