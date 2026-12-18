package com.allocamion.service;

import com.allocamion.dao.NotificationDAO;
import com.allocamion.dao.UtilisateurDAO;
import com.allocamion.model.Notification;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class NotificationService {

    private final NotificationDAO notificationDAO;
    private final UtilisateurDAO utilisateurDAO;

    public NotificationService(NotificationDAO notificationDAO, UtilisateurDAO utilisateurDAO) {
        this.notificationDAO = notificationDAO;
        this.utilisateurDAO = utilisateurDAO;
    }

    private void validerChamps(Notification notification) {
        ValidationUtil.exigerNonNull(notification, "notification");
        ValidationUtil.exigerIdValide(notification.getIdUtilisateur(), "idUtilisateur");
        ValidationUtil.exigerNonVide(notification.getTitre(), "titre");
        ValidationUtil.exigerNonVide(notification.getMessage(), "message");

        if (utilisateurDAO.trouverParId(notification.getIdUtilisateur()).isEmpty()) {
            throw new ValidationException("idUtilisateur", "Utilisateur destinataire introuvable.");
        }
    }

    public Notification envoyer(Notification notification) {
        validerChamps(notification);

        notification.setTitre(notification.getTitre().trim());
        notification.setMessage(notification.getMessage().trim());
        notification.setLue(false);
        notification.setDateCreation(LocalDateTime.now());

        return notificationDAO.ajouter(notification);
    }

    public Notification envoyer(int idUtilisateur, String titre, String message) {
        Notification notification = new Notification();
        notification.setIdUtilisateur(idUtilisateur);
        notification.setTitre(titre);
        notification.setMessage(message);
        return envoyer(notification);
    }

    public void marquerCommeLue(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        trouverParId(id);
        notificationDAO.marquerCommeLue(id);
    }

    public void changerEtatLecture(int id, boolean lue) {
        Notification notification = trouverParId(id);
        notification.setLue(lue);
        notificationDAO.modifier(notification);
    }

    public void marquerToutesCommeLues(int idUtilisateur) {
        ValidationUtil.exigerIdValide(idUtilisateur, "idUtilisateur");
        for (Notification notification : notificationDAO.trouverNonLues(idUtilisateur)) {
            notificationDAO.marquerCommeLue(notification.getId());
        }
    }

    public void supprimer(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        trouverParId(id);
        notificationDAO.supprimer(id);
    }

    public Notification trouverParId(int id) {
        ValidationUtil.exigerIdValide(id, "id");
        Optional<Notification> resultat = notificationDAO.trouverParId(id);
        if (resultat.isEmpty()) {
            throw new ValidationException("Notification introuvable.");
        }
        return resultat.get();
    }

    public List<Notification> trouverParUtilisateur(int idUtilisateur) {
        ValidationUtil.exigerIdValide(idUtilisateur, "idUtilisateur");
        return notificationDAO.trouverParUtilisateur(idUtilisateur);
    }

    public List<Notification> trouverNonLues(int idUtilisateur) {
        ValidationUtil.exigerIdValide(idUtilisateur, "idUtilisateur");
        return notificationDAO.trouverNonLues(idUtilisateur);
    }

    public int compterNonLues(int idUtilisateur) {
        ValidationUtil.exigerIdValide(idUtilisateur, "idUtilisateur");
        return notificationDAO.compterNonLues(idUtilisateur);
    }

    public List<Notification> lister(int page, int taille) {
        if (page < 0 || taille <= 0) {
            throw new ValidationException("La page doit être positive ou nulle et la taille strictement positive.");
        }
        return notificationDAO.trouverPage(page, taille);
    }
}
