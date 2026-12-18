package com.allocamion.dao;

import com.allocamion.model.Notification;

import java.util.List;

public interface NotificationDAO extends GenericDAO<Notification> {

    List<Notification> trouverParUtilisateur(int idUtilisateur);

    List<Notification> trouverNonLues(int idUtilisateur);

    int compterNonLues(int idUtilisateur);

    void marquerCommeLue(int id);
}