package com.allocamion.model;

import java.time.LocalDateTime;

public class Prestation {

    public enum EtatPrestation {
        PLANIFIEE,
        EN_PREPARATION,
        EN_COURS,
        TERMINEE,
        ANNULEE
    }

    // Attributs
    private int id;
    private int idClient;
    private int idReservation;
    private int idVehicule;
    private LocalDateTime dateDebut;
    private LocalDateTime dateFin;
    private EtatPrestation etat;
    private String observations;

    // Constructeur vide
    public Prestation() {
    }

    // Constructeur avec paramètres
    public Prestation(int id, int idClient, int idReservation, int idVehicule,
                      LocalDateTime dateDebut, LocalDateTime dateFin,
                      EtatPrestation etat, String observations) {
        this.id = id;
        this.idClient = idClient;
        this.idReservation = idReservation;
        this.idVehicule = idVehicule;
        this.dateDebut = dateDebut;
        this.dateFin = dateFin;
        this.etat = etat;
        this.observations = observations;
    }

    // Getters et Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getIdClient() { return idClient; }
    public void setIdClient(int idClient) { this.idClient = idClient; }

    public int getIdReservation() { return idReservation; }
    public void setIdReservation(int idReservation) { this.idReservation = idReservation; }

    public int getIdVehicule() { return idVehicule; }
    public void setIdVehicule(int idVehicule) { this.idVehicule = idVehicule; }

    public LocalDateTime getDateDebut() { return dateDebut; }
    public void setDateDebut(LocalDateTime dateDebut) { this.dateDebut = dateDebut; }

    public LocalDateTime getDateFin() { return dateFin; }
    public void setDateFin(LocalDateTime dateFin) { this.dateFin = dateFin; }

    public EtatPrestation getEtat() { return etat; }
    public void setEtat(EtatPrestation etat) { this.etat = etat; }

    public String getObservations() { return observations; }
    public void setObservations(String observations) { this.observations = observations; }
}