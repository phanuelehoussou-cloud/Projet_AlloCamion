package com.allocamion.model;

public class Parametre {

    // Attributs
    private int id;
    private String cle;
    private String valeur;
    private String description;

    // Constructeur vide
    public Parametre() {
    }

    // Constructeur avec paramètres
    public Parametre(int id, String cle, String valeur, String description) {
        this.id = id;
        this.cle = cle;
        this.valeur = valeur;
        this.description = description;
    }

    // Getters et Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getCle() { return cle; }
    public void setCle(String cle) { this.cle = cle; }

    public String getValeur() { return valeur; }
    public void setValeur(String valeur) { this.valeur = valeur; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}