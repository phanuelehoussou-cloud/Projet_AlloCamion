package com.allocamion.service;

import com.allocamion.dao.ClientDAO;
import com.allocamion.dao.DemandeDAO;
import com.allocamion.dao.DevisDAO;
import com.allocamion.dao.PaiementDAO;
import com.allocamion.dao.PrestationDAO;
import com.allocamion.model.Client;
import com.allocamion.model.Client.TypeClient;
import com.allocamion.util.RegleGestionException;
import com.allocamion.util.RegleGestionException.CodeRegle;
import com.allocamion.util.ValidationException;
import com.allocamion.util.ValidationUtil;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public class ClientService {

    private final ClientDAO clientDAO;
    private final DemandeDAO demandeDAO;
    private final DevisDAO devisDAO;
    private final PrestationDAO prestationDAO;
    private final PaiementDAO paiementDAO;

    public ClientService(ClientDAO clientDAO) {
        this(clientDAO, null, null, null, null);
    }

    public ClientService(ClientDAO clientDAO, DemandeDAO demandeDAO, DevisDAO devisDAO,
                         PrestationDAO prestationDAO, PaiementDAO paiementDAO) {
        this.clientDAO = clientDAO;
        this.demandeDAO = demandeDAO;
        this.devisDAO = devisDAO;
        this.prestationDAO = prestationDAO;
        this.paiementDAO = paiementDAO;
    }

    // Validation du format des champs (sans accès à la base)
    private void validerChamps(Client client) {
        ValidationUtil.exigerNonNull(client, "client");
        ValidationUtil.exigerNonVide(client.getNom(), "nom");
        ValidationUtil.exigerNonNull(client.getTypeClient(), "typeClient");
        ValidationUtil.exigerTelephone(client.getTelephone());

        // Le prénom n'est obligatoire que pour un particulier.
        if (client.getTypeClient() == TypeClient.PARTICULIER) {
            ValidationUtil.exigerNonVide(client.getPrenom(), "prenom");
        }

        // Email facultatif, mais s'il est renseigné, il doit être valide
        String email = client.getEmail();
        if (email != null && !email.trim().isEmpty()) {
            ValidationUtil.exigerEmail(email);
            client.setEmail(email.trim());
        } else {
            client.setEmail(null);
        }
    }

    public Client ajouter(Client client) {
        validerChamps(client);

        // Unicité de l'email
        if (client.getEmail() != null && clientDAO.emailExiste(client.getEmail())) {
            throw new ValidationException("email", "Cet email est déjà utilisé.");
        }

        // Nettoyage et valeurs automatiques
        client.setNom(client.getNom().trim());
        client.setDateInscription(LocalDate.now());

        // Le DAO renvoie le client avec son id
        return clientDAO.ajouter(client);
    }

    public void modifier(Client client) {
        validerChamps(client);
        ValidationUtil.exigerIdValide(client.getId(), "id");

        // Relecture du client actuel : vérifie qu'il existe et sert de comparaison
        Client actuel = trouverParId(client.getId());

        // On ne teste le doublon que si l'email a changé
        String nouvelEmail = client.getEmail();
        if (nouvelEmail != null && !nouvelEmail.equals(actuel.getEmail())
                && clientDAO.emailExiste(nouvelEmail)) {
            throw new ValidationException("email", "Cet email est déjà utilisé.");
        }

        client.setNom(client.getNom().trim());
        // La date d'inscription ne se modifie pas
        client.setDateInscription(actuel.getDateInscription());

        clientDAO.modifier(client);
    }

    public void supprimer(int id) {
        ValidationUtil.exigerIdValide(id, "id");

        // Lance "Client introuvable." si l'id n'existe pas
        trouverParId(id);

        // RG13 : contrôle de suppression d'un client lié à des opérations
        if (demandeDAO != null && !demandeDAO.trouverParClient(id).isEmpty()) {
            throw new RegleGestionException(CodeRegle.RG13,
                    "Impossible de supprimer un client ayant des demandes enregistrées.");
        }
        if (devisDAO != null && !devisDAO.trouverParClient(id).isEmpty()) {
            throw new RegleGestionException(CodeRegle.RG13,
                    "Impossible de supprimer un client ayant des devis enregistrés.");
        }
        if (prestationDAO != null && !prestationDAO.trouverParClient(id).isEmpty()) {
            throw new RegleGestionException(CodeRegle.RG13,
                    "Impossible de supprimer un client ayant des prestations enregistrées.");
        }
        if (paiementDAO != null && !paiementDAO.trouverParClient(id).isEmpty()) {
            throw new RegleGestionException(CodeRegle.RG13,
                    "Impossible de supprimer un client ayant des paiements enregistrés.");
        }

        clientDAO.supprimer(id);
    }

    public Client trouverParId(int id) {
        ValidationUtil.exigerIdValide(id, "id");

        Optional<Client> resultat = clientDAO.trouverParId(id);
        if (resultat.isEmpty()) {
            throw new ValidationException("Client introuvable.");
        }
        return resultat.get();
    }

    public List<Client> lister(int page, int taille) {
        if (page < 0 || taille <= 0) {
            throw new ValidationException("La page doit être positive ou nulle et la taille strictement positive.");
        }
        return clientDAO.trouverPage(page, taille);
    }

    public List<Client> rechercher(String motCle) {
        if (motCle == null || motCle.trim().isEmpty()) {
            return clientDAO.trouverTous();
        }
        return clientDAO.rechercher(motCle.trim());
    }
}