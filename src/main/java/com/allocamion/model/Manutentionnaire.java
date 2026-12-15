package com.allocamion.model;

public class Manutentionnaire {

    public enum StatutManutentionnaire {
        ACTIF,
        INACTIF
    }

    // Attributs
    private int id;
    private String nom;
    private String prenom;
    private String telephone;
    private String adresse;
    private String competences;
    private boolean disponible;
    private StatutManutentionnaire statut;

    // Constructeur vide
    public Manutentionnaire() {
    }

    // Constructeur avec paramètres
    public Manutentionnaire(int id, String nom, String prenom, String telephone, String adresse,
                            String competences, boolean disponible, StatutManutentionnaire statut) {
        this.id = id;
        this.nom = nom;
        this.prenom = prenom;
        this.telephone = telephone;
        this.adresse = adresse;
        this.competences = competences;
        this.disponible = disponible;
        this.statut = statut;
    }

    // Getters et Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getPrenom() { return prenom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }

    public String getTelephone() { return telephone; }
    public void setTelephone(String telephone) { this.telephone = telephone; }

    public String getAdresse() { return adresse; }
    public void setAdresse(String adresse) { this.adresse = adresse; }

    public String getCompetences() { return competences; }
    public void setCompetences(String competences) { this.competences = competences; }

    public boolean isDisponible() { return disponible; }
    public void setDisponible(boolean disponible) { this.disponible = disponible; }

    public StatutManutentionnaire getStatut() { return statut; }
    public void setStatut(StatutManutentionnaire statut) { this.statut = statut; }
}