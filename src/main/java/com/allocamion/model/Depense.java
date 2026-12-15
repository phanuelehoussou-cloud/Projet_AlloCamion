package com.allocamion.model;

import java.time.LocalDate;

public class Depense {

    // Attributs
    private int id;
    private String libelle;
    private double montant;
    private LocalDate dateDepense;
    private String categorie;
    private Integer idPrestation;   // nullable
    private int idUtilisateur;

    // Constructeur vide
    public Depense() {
    }

    // Constructeur avec paramètres
    public Depense(int id, String libelle, double montant, LocalDate dateDepense,
                   String categorie, Integer idPrestation, int idUtilisateur) {
        this.id = id;
        this.libelle = libelle;
        this.montant = montant;
        this.dateDepense = dateDepense;
        this.categorie = categorie;
        this.idPrestation = idPrestation;
        this.idUtilisateur = idUtilisateur;
    }

    // Getters et Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }

    public double getMontant() { return montant; }
    public void setMontant(double montant) { this.montant = montant; }

    public LocalDate getDateDepense() { return dateDepense; }
    public void setDateDepense(LocalDate dateDepense) { this.dateDepense = dateDepense; }

    public String getCategorie() { return categorie; }
    public void setCategorie(String categorie) { this.categorie = categorie; }

    public Integer getIdPrestation() { return idPrestation; }
    public void setIdPrestation(Integer idPrestation) { this.idPrestation = idPrestation; }

    public int getIdUtilisateur() { return idUtilisateur; }
    public void setIdUtilisateur(int idUtilisateur) { this.idUtilisateur = idUtilisateur; }
}