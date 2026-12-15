package com.allocamion.model;

import java.time.LocalDate;

public class Reclamation {

    public enum StatutReclamation {
        OUVERTE,
        EN_COURS,
        RESOLUE,
        REJETEE
    }

    // Attributs
    private int id;
    private String reference;
    private int idClient;
    private int idPrestation;
    private String description;
    private LocalDate dateEnregistrement;
    private StatutReclamation statut;
    private String commentaireTraitement;

    // Constructeur vide
    public Reclamation() {
    }

    // Constructeur avec paramètres
    public Reclamation(int id, String reference, int idClient, int idPrestation, String description,
                       LocalDate dateEnregistrement, StatutReclamation statut,
                       String commentaireTraitement) {
        this.id = id;
        this.reference = reference;
        this.idClient = idClient;
        this.idPrestation = idPrestation;
        this.description = description;
        this.dateEnregistrement = dateEnregistrement;
        this.statut = statut;
        this.commentaireTraitement = commentaireTraitement;
    }

    // Getters et Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }

    public int getIdClient() { return idClient; }
    public void setIdClient(int idClient) { this.idClient = idClient; }

    public int getIdPrestation() { return idPrestation; }
    public void setIdPrestation(int idPrestation) { this.idPrestation = idPrestation; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public LocalDate getDateEnregistrement() { return dateEnregistrement; }
    public void setDateEnregistrement(LocalDate dateEnregistrement) { this.dateEnregistrement = dateEnregistrement; }

    public StatutReclamation getStatut() { return statut; }
    public void setStatut(StatutReclamation statut) { this.statut = statut; }

    public String getCommentaireTraitement() { return commentaireTraitement; }
    public void setCommentaireTraitement(String commentaireTraitement) { this.commentaireTraitement = commentaireTraitement; }
}