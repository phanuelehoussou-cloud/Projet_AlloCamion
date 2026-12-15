package com.allocamion.model;

import java.time.LocalDateTime;

public class Notification {

    // Attributs
    private int id;
    private int idUtilisateur;
    private String titre;
    private String message;
    private boolean lue;
    private LocalDateTime dateCreation;

    // Constructeur vide
    public Notification() {
    }

    // Constructeur avec paramètres
    public Notification(int id, int idUtilisateur, String titre, String message,
                        boolean lue, LocalDateTime dateCreation) {
        this.id = id;
        this.idUtilisateur = idUtilisateur;
        this.titre = titre;
        this.message = message;
        this.lue = lue;
        this.dateCreation = dateCreation;
    }

    // Getters et Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getIdUtilisateur() { return idUtilisateur; }
    public void setIdUtilisateur(int idUtilisateur) { this.idUtilisateur = idUtilisateur; }

    public String getTitre() { return titre; }
    public void setTitre(String titre) { this.titre = titre; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public boolean isLue() { return lue; }
    public void setLue(boolean lue) { this.lue = lue; }

    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }
}