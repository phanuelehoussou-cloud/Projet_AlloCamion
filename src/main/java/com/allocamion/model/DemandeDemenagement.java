package com.allocamion.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class DemandeDemenagement {

    public enum StatutDemande {
        NOUVELLE,
        EN_ETUDE,
        DEVIS_ETABLI,
        ACCEPTEE,
        REFUSEE,
        ANNULEE
    }

    // Attributs
    private int id;
    private String reference;
    private int idClient;
    private String adresseDepart;
    private String adresseArrivee;
    private LocalDate dateSouhaitee;
    private String typeLogement;
    private String descriptionBiens;
    private double volumeEstimatif;
    private String servicesComplementaires;
    private String observations;
    private StatutDemande statut;
    private LocalDateTime dateCreation;

    // Constructeur vide
    public DemandeDemenagement() {
    }

    // Constructeur avec paramètres
    public DemandeDemenagement(int id, String reference, int idClient, String adresseDepart,
                               String adresseArrivee, LocalDate dateSouhaitee, String typeLogement,
                               String descriptionBiens, double volumeEstimatif,
                               String servicesComplementaires, String observations,
                               StatutDemande statut, LocalDateTime dateCreation) {
        this.id = id;
        this.reference = reference;
        this.idClient = idClient;
        this.adresseDepart = adresseDepart;
        this.adresseArrivee = adresseArrivee;
        this.dateSouhaitee = dateSouhaitee;
        this.typeLogement = typeLogement;
        this.descriptionBiens = descriptionBiens;
        this.volumeEstimatif = volumeEstimatif;
        this.servicesComplementaires = servicesComplementaires;
        this.observations = observations;
        this.statut = statut;
        this.dateCreation = dateCreation;
    }

    // Getters et Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }

    public int getIdClient() { return idClient; }
    public void setIdClient(int idClient) { this.idClient = idClient; }

    public String getAdresseDepart() { return adresseDepart; }
    public void setAdresseDepart(String adresseDepart) { this.adresseDepart = adresseDepart; }

    public String getAdresseArrivee() { return adresseArrivee; }
    public void setAdresseArrivee(String adresseArrivee) { this.adresseArrivee = adresseArrivee; }

    public LocalDate getDateSouhaitee() { return dateSouhaitee; }
    public void setDateSouhaitee(LocalDate dateSouhaitee) { this.dateSouhaitee = dateSouhaitee; }

    public String getTypeLogement() { return typeLogement; }
    public void setTypeLogement(String typeLogement) { this.typeLogement = typeLogement; }

    public String getDescriptionBiens() { return descriptionBiens; }
    public void setDescriptionBiens(String descriptionBiens) { this.descriptionBiens = descriptionBiens; }

    public double getVolumeEstimatif() { return volumeEstimatif; }
    public void setVolumeEstimatif(double volumeEstimatif) { this.volumeEstimatif = volumeEstimatif; }

    public String getServicesComplementaires() { return servicesComplementaires; }
    public void setServicesComplementaires(String servicesComplementaires) { this.servicesComplementaires = servicesComplementaires; }

    public String getObservations() { return observations; }
    public void setObservations(String observations) { this.observations = observations; }

    public StatutDemande getStatut() { return statut; }
    public void setStatut(StatutDemande statut) { this.statut = statut; }

    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }
}