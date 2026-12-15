package com.allocamion.model;

public class DetailDevis {

    // Attributs
    private int id;
    private int idDevis;
    private String designation;
    private int quantite;
    private double prixUnitaire;
    private double montant;

    // Constructeur vide
    public DetailDevis() {
    }

    // Constructeur avec paramètres
    public DetailDevis(int id, int idDevis, String designation, int quantite,
                       double prixUnitaire, double montant) {
        this.id = id;
        this.idDevis = idDevis;
        this.designation = designation;
        this.quantite = quantite;
        this.prixUnitaire = prixUnitaire;
        this.montant = montant;
    }

    // Calcul du montant de la ligne
    public double calculerMontant() {
        return quantite * prixUnitaire;
    }

    // Getters et Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getIdDevis() { return idDevis; }
    public void setIdDevis(int idDevis) { this.idDevis = idDevis; }

    public String getDesignation() { return designation; }
    public void setDesignation(String designation) { this.designation = designation; }

    public int getQuantite() { return quantite; }
    public void setQuantite(int quantite) { this.quantite = quantite; }

    public double getPrixUnitaire() { return prixUnitaire; }
    public void setPrixUnitaire(double prixUnitaire) { this.prixUnitaire = prixUnitaire; }

    public double getMontant() { return montant; }
    public void setMontant(double montant) { this.montant = montant; }
}