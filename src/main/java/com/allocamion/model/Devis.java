package com.allocamion.model;

import java.time.LocalDate;

public class Devis {

    public enum StatutDevis {
        BROUILLON,
        EMIS,
        ACCEPTE,
        REFUSE,
        EXPIRE
    }

    // Attributs
    private int id;
    private String reference;
    private int idClient;
    private int idDemande;
    private double coutTransport;
    private double coutManutention;
    private double coutEmballage;
    private double coutInstallation;
    private double autresFrais;
    private double montantTotal;
    private LocalDate dateEmission;
    private LocalDate dateValidite;
    private StatutDevis statut;

    // Constructeur vide
    public Devis() {
    }

    // Constructeur avec paramètres
    public Devis(int id, String reference, int idClient, int idDemande, double coutTransport,
                 double coutManutention, double coutEmballage, double coutInstallation,
                 double autresFrais, double montantTotal, LocalDate dateEmission,
                 LocalDate dateValidite, StatutDevis statut) {
        this.id = id;
        this.reference = reference;
        this.idClient = idClient;
        this.idDemande = idDemande;
        this.coutTransport = coutTransport;
        this.coutManutention = coutManutention;
        this.coutEmballage = coutEmballage;
        this.coutInstallation = coutInstallation;
        this.autresFrais = autresFrais;
        this.montantTotal = montantTotal;
        this.dateEmission = dateEmission;
        this.dateValidite = dateValidite;
        this.statut = statut;
    }

    // Calcul du montant total (RG09)
    public double calculerMontantTotal() {
        return coutTransport + coutManutention + coutEmballage + coutInstallation + autresFrais;
    }

    // Getters et Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }

    public int getIdClient() { return idClient; }
    public void setIdClient(int idClient) { this.idClient = idClient; }

    public int getIdDemande() { return idDemande; }
    public void setIdDemande(int idDemande) { this.idDemande = idDemande; }

    public double getCoutTransport() { return coutTransport; }
    public void setCoutTransport(double coutTransport) { this.coutTransport = coutTransport; }

    public double getCoutManutention() { return coutManutention; }
    public void setCoutManutention(double coutManutention) { this.coutManutention = coutManutention; }

    public double getCoutEmballage() { return coutEmballage; }
    public void setCoutEmballage(double coutEmballage) { this.coutEmballage = coutEmballage; }

    public double getCoutInstallation() { return coutInstallation; }
    public void setCoutInstallation(double coutInstallation) { this.coutInstallation = coutInstallation; }

    public double getAutresFrais() { return autresFrais; }
    public void setAutresFrais(double autresFrais) { this.autresFrais = autresFrais; }

    public double getMontantTotal() { return montantTotal; }
    public void setMontantTotal(double montantTotal) { this.montantTotal = montantTotal; }

    public LocalDate getDateEmission() { return dateEmission; }
    public void setDateEmission(LocalDate dateEmission) { this.dateEmission = dateEmission; }

    public LocalDate getDateValidite() { return dateValidite; }
    public void setDateValidite(LocalDate dateValidite) { this.dateValidite = dateValidite; }

    public StatutDevis getStatut() { return statut; }
    public void setStatut(StatutDevis statut) { this.statut = statut; }
}