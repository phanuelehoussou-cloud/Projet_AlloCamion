package com.allocamion.model;

import java.time.LocalDateTime;

public class HistoriqueAction {

    // Attributs
    private int id;
    private int idUtilisateur;
    private String action;
    private String entiteConcernee;
    private int idEntite;
    private String details;
    private LocalDateTime dateAction;

    // Constructeur vide
    public HistoriqueAction() {
    }

    // Constructeur avec paramètres
    public HistoriqueAction(int id, int idUtilisateur, String action, String entiteConcernee,
                            int idEntite, String details, LocalDateTime dateAction) {
        this.id = id;
        this.idUtilisateur = idUtilisateur;
        this.action = action;
        this.entiteConcernee = entiteConcernee;
        this.idEntite = idEntite;
        this.details = details;
        this.dateAction = dateAction;
    }

    // Getters et Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getIdUtilisateur() { return idUtilisateur; }
    public void setIdUtilisateur(int idUtilisateur) { this.idUtilisateur = idUtilisateur; }

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }

    public String getEntiteConcernee() { return entiteConcernee; }
    public void setEntiteConcernee(String entiteConcernee) { this.entiteConcernee = entiteConcernee; }

    public int getIdEntite() { return idEntite; }
    public void setIdEntite(int idEntite) { this.idEntite = idEntite; }

    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }

    public LocalDateTime getDateAction() { return dateAction; }
    public void setDateAction(LocalDateTime dateAction) { this.dateAction = dateAction; }
}