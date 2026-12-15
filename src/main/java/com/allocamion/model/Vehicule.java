package com.allocamion.model;

public class Vehicule {

    public enum TypeVehicule {
        CAMIONNETTE,
        CAMION,
        FOURGON,
        POIDS_LOURD
    }
    public enum EtatVehicule {
        BON,
        A_REVISER,
        EN_PANNE
    }

    private int id;
    private String immatriculation;
    private String marque;
    private String modele;
    private TypeVehicule typeVehicule;
    private double capaciteChargement;
    private int idTransporteur;
    private EtatVehicule etat;
    private boolean disponible;

    public Vehicule() {
    }

    public Vehicule(int id, String immatriculation, String marque, String modele, TypeVehicule typeVehicule, double capaciteChargement, int idTransporteur, EtatVehicule etat, boolean disponible) {
        this.id = id;
        this.immatriculation = immatriculation;
        this.marque = marque;
        this.modele = modele;
        this.typeVehicule = typeVehicule;
        this.capaciteChargement = capaciteChargement;
        this.idTransporteur = idTransporteur;
        this.etat = etat;
        this.disponible = disponible;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getImmatriculation() {
        return immatriculation;
    }

    public void setImmatriculation(String immatriculation) {
        this.immatriculation = immatriculation;
    }

    public String getMarque() {
        return marque;
    }

    public void setMarque(String marque) {
        this.marque = marque;
    }

    public String getModele() {
        return modele;
    }

    public void setModele(String modele) {
        this.modele = modele;
    }

    public TypeVehicule getTypeVehicule() {
        return typeVehicule;
    }

    public void setTypeVehicule(TypeVehicule typeVehicule) {
        this.typeVehicule = typeVehicule;
    }

    public double getCapaciteChargement() {
        return capaciteChargement;
    }

    public void setCapaciteChargement(double capaciteChargement) {
        this.capaciteChargement = capaciteChargement;
    }

    public int getIdTransporteur() {
        return idTransporteur;
    }

    public void setIdTransporteur(int idTransporteur) {
        this.idTransporteur = idTransporteur;
    }

    public EtatVehicule getEtat() {
        return etat;
    }

    public void setEtat(EtatVehicule etat) {
        this.etat = etat;
    }

    public boolean isDisponible() {
        return disponible;
    }

    public void setDisponible(boolean disponible) {
        this.disponible = disponible;
    }
}