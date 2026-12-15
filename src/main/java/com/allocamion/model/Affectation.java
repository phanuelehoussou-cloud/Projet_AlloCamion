package com.allocamion.model;

import java.time.LocalDateTime;

public class Affectation {

    public enum TypeRessource {
        VEHICULE,
        TRANSPORTEUR,
        MANUTENTIONNAIRE
    }

    // Attributs
    private int id;
    private int idReservation;
    private TypeRessource typeRessource;
    private int idRessource;
    private LocalDateTime dateHeureDebut;
    private LocalDateTime dateHeureFin;
    private LocalDateTime dateAffectation;

    // Constructeur vide
    public Affectation() {
    }

    // Constructeur avec paramètres
    public Affectation(int id, int idReservation, TypeRessource typeRessource, int idRessource,
                       LocalDateTime dateHeureDebut, LocalDateTime dateHeureFin,
                       LocalDateTime dateAffectation) {
        this.id = id;
        this.idReservation = idReservation;
        this.typeRessource = typeRessource;
        this.idRessource = idRessource;
        this.dateHeureDebut = dateHeureDebut;
        this.dateHeureFin = dateHeureFin;
        this.dateAffectation = dateAffectation;
    }

    // Getters et Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getIdReservation() { return idReservation; }
    public void setIdReservation(int idReservation) { this.idReservation = idReservation; }

    public TypeRessource getTypeRessource() { return typeRessource; }
    public void setTypeRessource(TypeRessource typeRessource) { this.typeRessource = typeRessource; }

    public int getIdRessource() { return idRessource; }
    public void setIdRessource(int idRessource) { this.idRessource = idRessource; }

    public LocalDateTime getDateHeureDebut() { return dateHeureDebut; }
    public void setDateHeureDebut(LocalDateTime dateHeureDebut) { this.dateHeureDebut = dateHeureDebut; }

    public LocalDateTime getDateHeureFin() { return dateHeureFin; }
    public void setDateHeureFin(LocalDateTime dateHeureFin) { this.dateHeureFin = dateHeureFin; }

    public LocalDateTime getDateAffectation() { return dateAffectation; }
    public void setDateAffectation(LocalDateTime dateAffectation) { this.dateAffectation = dateAffectation; }
}