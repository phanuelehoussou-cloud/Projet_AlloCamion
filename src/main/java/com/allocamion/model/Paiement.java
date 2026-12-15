package com.allocamion.model;

import java.time.LocalDate;

public class Paiement {

    public enum ModePaiement {
        ESPECES,
        VIREMENT,
        CHEQUE,
        MOBILE_MONEY
    }

    public enum StatutPaiement {
        NON_PAYE,
        PARTIELLEMENT_PAYE,
        PAYE
    }

    // Attributs
    private int id;
    private String reference;
    private int idClient;
    private int idReservation;
    private Integer idPrestation;   // nullable (RG10)
    private double montantPaye;
    private LocalDate datePaiement;
    private ModePaiement modePaiement;
    private StatutPaiement statut;

    // Constructeur vide
    public Paiement() {
    }

    // Constructeur avec paramètres
    public Paiement(int id, String reference, int idClient, int idReservation, Integer idPrestation,
                    double montantPaye, LocalDate datePaiement, ModePaiement modePaiement,
                    StatutPaiement statut) {
        this.id = id;
        this.reference = reference;
        this.idClient = idClient;
        this.idReservation = idReservation;
        this.idPrestation = idPrestation;
        this.montantPaye = montantPaye;
        this.datePaiement = datePaiement;
        this.modePaiement = modePaiement;
        this.statut = statut;
    }

    // Getters et Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }

    public int getIdClient() { return idClient; }
    public void setIdClient(int idClient) { this.idClient = idClient; }

    public int getIdReservation() { return idReservation; }
    public void setIdReservation(int idReservation) { this.idReservation = idReservation; }

    public Integer getIdPrestation() { return idPrestation; }
    public void setIdPrestation(Integer idPrestation) { this.idPrestation = idPrestation; }

    public double getMontantPaye() { return montantPaye; }
    public void setMontantPaye(double montantPaye) { this.montantPaye = montantPaye; }

    public LocalDate getDatePaiement() { return datePaiement; }
    public void setDatePaiement(LocalDate datePaiement) { this.datePaiement = datePaiement; }

    public ModePaiement getModePaiement() { return modePaiement; }
    public void setModePaiement(ModePaiement modePaiement) { this.modePaiement = modePaiement; }

    public StatutPaiement getStatut() { return statut; }
    public void setStatut(StatutPaiement statut) { this.statut = statut; }
}