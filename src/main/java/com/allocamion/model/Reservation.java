package com.allocamion.model;

import java.time.LocalDateTime;

public class Reservation {

    public enum StatutReservation {
        EN_ATTENTE,
        CONFIRMEE,
        ANNULEE
    }

    // Attributs
    private int id;
    private String reference;
    private int idDemande;
    private LocalDateTime dateHeureDebut;
    private LocalDateTime dateHeureFin;
    private StatutReservation statut;
    private LocalDateTime dateCreation;

    // Constructeur vide
    public Reservation() {
    }

    // Constructeur avec paramètres
    public Reservation(int id, String reference, int idDemande, LocalDateTime dateHeureDebut,
                       LocalDateTime dateHeureFin, StatutReservation statut, LocalDateTime dateCreation) {
        this.id = id;
        this.reference = reference;
        this.idDemande = idDemande;
        this.dateHeureDebut = dateHeureDebut;
        this.dateHeureFin = dateHeureFin;
        this.statut = statut;
        this.dateCreation = dateCreation;
    }

    // Getters et Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }

    public int getIdDemande() { return idDemande; }
    public void setIdDemande(int idDemande) { this.idDemande = idDemande; }

    public LocalDateTime getDateHeureDebut() { return dateHeureDebut; }
    public void setDateHeureDebut(LocalDateTime dateHeureDebut) { this.dateHeureDebut = dateHeureDebut; }

    public LocalDateTime getDateHeureFin() { return dateHeureFin; }
    public void setDateHeureFin(LocalDateTime dateHeureFin) { this.dateHeureFin = dateHeureFin; }

    public StatutReservation getStatut() { return statut; }
    public void setStatut(StatutReservation statut) { this.statut = statut; }

    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }
}