package com.allocamion.model;

public class Transporteur {

    public enum StatutDisponibilite {
        DISPONIBLE,
        INDISPONIBLE
    }
    private int id;
    private String nom;
    private String prenom;              // optionnel si raison sociale
    private String telephone;
    private String adresse;
    private String numeroPermis;
    private String informationsProfessionnelles;
    private StatutDisponibilite disponibilite;
    private boolean actif;

    public Transporteur() {
    }

    public Transporteur(boolean actif, StatutDisponibilite disponibilite, String informationsProfessionnelles, String numeroPermis, String adresse, String telephone, String prenom, String nom, int id) {
        this.actif = actif;
        this.disponibilite = disponibilite;
        this.informationsProfessionnelles = informationsProfessionnelles;
        this.numeroPermis = numeroPermis;
        this.adresse = adresse;
        this.telephone = telephone;
        this.prenom = prenom;
        this.nom = nom;
        this.id = id;
    }

    public boolean isActif() {
        return actif;
    }

    public void setActif(boolean actif) {
        this.actif = actif;
    }

    public StatutDisponibilite getDisponibilite() {
        return disponibilite;
    }

    public void setDisponibilite(StatutDisponibilite disponibilite) {
        this.disponibilite = disponibilite;
    }

    public String getInformationsProfessionnelles() {
        return informationsProfessionnelles;
    }

    public void setInformationsProfessionnelles(String informationsProfessionnelles) {
        this.informationsProfessionnelles = informationsProfessionnelles;
    }

    public String getNumeroPermis() {
        return numeroPermis;
    }

    public void setNumeroPermis(String numeroPermis) {
        this.numeroPermis = numeroPermis;
    }

    public String getAdresse() {
        return adresse;
    }

    public void setAdresse(String adresse) {
        this.adresse = adresse;
    }

    public String getTelephone() {
        return telephone;
    }

    public void setTelephone(String telephone) {
        this.telephone = telephone;
    }

    public String getPrenom() {
        return prenom;
    }

    public void setPrenom(String prenom) {
        this.prenom = prenom;
    }

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = nom;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }
}