# Documentation Technique — Backend Java SE (ALLÔCAMION)

**Responsable :** EHOUSSOU Phanuel  
**Périmètre :** Couche métier Java SE (`model`, `util`, contrats `dao`, `service`) et tests unitaires associés.

---

## 1. Architecture et packages

| Package | Rôle | Contenu |
| :--- | :--- | :--- |
| `com.allocamion.model` | Entités métier et énumérations | 18 classes (`Client`, `DemandeDemenagement`, `Devis`, `DetailDevis`, `Reservation`, `Affectation`, `Prestation`, `Paiement`, `Depense`, `Reclamation`, `Vehicule`, `Transporteur`, `Manutentionnaire`, `Utilisateur`, `Role`, `Parametre`, `HistoriqueAction`, `Notification`) |
| `com.allocamion.util` | Utilitaires transverses et exceptions | `ValidationUtil`, `PasswordUtil`, `ReferenceUtil`, `RapportExportUtil`, `ValidationException`, `RegleGestionException` (`RG01`–`RG14`), `AccesRefuseException`, `DaoException` |
| `com.allocamion.dao` | Contrats d'accès aux données | `GenericDAO<T>` + 18 interfaces DAO spécialisées |
| `com.allocamion.service` | Logique métier et règles de gestion | 20 classes de service |

---

## 2. Services implémentés (`com.allocamion.service`)

### Sécurité & Administration
* **`AuthService`** : Connexion par login/mot de passe (PBKDF2-HMAC-SHA256), changement de mot de passe, ouverture/fermeture de session avec chargement du rôle.
* **`SessionService`** : Gestion de la session utilisateur active et contrôle d'autorisations par fonctionnalité (`RG12`) pour les 4 profils (*Administrateur*, *Agent de gestion*, *Responsable logistique*, *Agent financier*).
* **`UtilisateurService`** : CRUD utilisateurs, unicité du login, hachage des mots de passe, attribution de rôle, activation/désactivation, réinitialisation mot de passe.
* **`RoleService`** : CRUD rôles, unicité du nom, recherche par nom.
* **`ParametreService`** : CRUD paramètres clé/valeur de l'application.
* **`HistoriqueService`** : Enregistrement et consultation des opérations récentes.
* **`NotificationService`** : Envoi, consultation et marquage comme lues des notifications.

### Ressources matérielles & humaines
* **`ClientService`** : CRUD clients, unicité email, recherche, pagination, protection `RG13` à la suppression.
* **`TransporteurService`** : CRUD transporteurs, activation/désactivation, disponibilité, recherche, protection `RG13` si des véhicules sont associés.
* **`VehiculeService`** : CRUD véhicules, unicité immatriculation, gestion d'état (`BON`, `A_REVISER`, `EN_PANNE`), disponibilité sur période (`RG05`, `RG06`), historique d'utilisation, protection `RG13`.
* **`ManutentionnaireService`** : CRUD manutentionnaires, statut `ACTIF`/`INACTIF`, disponibilité sur période (`RG07`).

### Cœur métier & Finances
* **`DemandeService`** : Enregistrement avec référence `DEM-YYYY-NNNN`, vérifications `RG02`/`RG03`, gestion des transitions de statuts, protection `RG13`.
* **`DevisService`** : Génération référence unique `DEV-YYYY-NNNN` (`RG08`), calcul automatique du total (`RG09`), gestion des lignes `DetailDevis`, émission/acceptation/refus, verrouillage `RG14` sur devis accepté.
* **`ReservationService`** : Création depuis demande (`RG04`), référence `RES-YYYY-NNNN`, modification planification, confirmation/annulation, calendrier, protection `RG13`.
* **`AffectationService`** : Affectation véhicule/transporteur/manutentionnaire avec contrôle de disponibilité et détection de conflits horaires (`RG05`, `RG06`, `RG07`).
* **`PrestationService`** : Suivi de l'exécution (`PLANIFIEE` → `EN_PREPARATION` → `EN_COURS` → `TERMINEE`/`ANNULEE`), interdiction `RG11`, protection `RG13`.
* **`PaiementService`** : Référence `PAI-YYYY-NNNN`, contrôle `RG10`, calcul automatique du solde restant et du statut (`PARTIELLEMENT_PAYE` / `PAYE`), protection financière `RG14`.
* **`DepenseService`** : Enregistrement et suivi des dépenses par prestation ou période.
* **`ReclamationService`** : Référence `REC-YYYY-NNNN`, traitement et clôture avec commentaire obligatoire.
* **`StatistiqueService`** : Indicateurs du tableau de bord et rapports d'activité (CA facturé, paiements reçus/restants, véhicules les plus utilisés, activité des transporteurs, dernières opérations).

---

## 3. Couverture des règles de gestion (`RG01` – `RG14`)

| Règle | Implémentation |
| :--- | :--- |
| `RG01` | Identifiant unique attribué par le DAO/BDD lors de `ClientService.ajouter` |
| `RG02` | `DemandeService` vérifie l'existence du client via `ClientDAO` |
| `RG03` | `DemandeService` exige `adresseDepart` et `adresseArrivee` non vides |
| `RG04` | `ReservationService` et `PrestationService` exigent une demande/réservation valide et acceptée |
| `RG05` | `AffectationService` et `PrestationService` bloquent tout véhicule indisponible ou `EN_PANNE` |
| `RG06` | `AffectationService` vérifie `affectationDAO.existeConflit(VEHICULE, ...)` |
| `RG07` | `AffectationService` vérifie `affectationDAO.existeConflit(MANUTENTIONNAIRE, ...)` |
| `RG08` | `DevisService` génère une référence annuelle unique et vérifie `devisDAO.referenceExiste` |
| `RG09` | `DevisService` recalcule systématiquement `devis.calculerMontantTotal()` |
| `RG10` | `PaiementService` impose le lien vers une réservation (et prestation le cas échéant) existante |
| `RG11` | `PrestationService` interdit de repasser une prestation `TERMINEE` à un autre état |
| `RG12` | `SessionService.verifierAutorisation(Fonctionnalite)` contrôle l'accès selon le rôle |
| `RG13` | Contrôles de dépendances avant suppression dans `ClientService`, `DemandeService`, `DevisService`, `ReservationService`, `PrestationService`, `VehiculeService`, `TransporteurService`, `PaiementService` |
| `RG14` | Interdiction de modifier/supprimer un devis `ACCEPTE` (`DevisService`) ou un paiement `PAYE` (`PaiementService`) |

---

## 4. Intégration avec les autres modules de l'équipe

* **Base de données / JDBC (ESSANE Jean-Noel)** : implémenter les 19 interfaces de `com.allocamion.dao` en s'appuyant sur `com.allocamion.database` (PostgreSQL). Les services reçoivent ces DAO par injection dans leurs constructeurs.
* **Interface JavaFX (EZOUA Emian Christ)** : instancier les services avec les DAO JDBC, conserver une instance unique de `SessionService` après `authService.connecter(login, motDePasse, sessionService)`, utiliser `sessionService.aAutorisation(...)` pour adapter les menus, et utiliser `RapportExportUtil` pour l'export/impression des devis et rapports.

---

## 5. Validation et résultats des tests unitaires

La suite [BackendTestSuite.java](file:///c:/Users/AHIBO/IdeaProjects/AlloCamion/src/test/java/com/allocamion/BackendTestSuite.java) valide les 12 scénarios métier de la section E.2 à l'aide d'implémentations DAO en mémoire (sans dépendance externe) :

* **Exécution (JDK 25.0.2) :** `12 / 12` scénarios réussis (`0` échec).
  1. Authentification, changement mot de passe et gestion des erreurs — `OK`
  2. Session et contrôle des droits d'accès (`RG12`) — `OK`
  3. Gestion des utilisateurs et rôles — `OK`
  4. Gestion des clients et suppression contrôlée (`RG01`, `RG13`) — `OK`
  5. Gestion des transporteurs, véhicules et manutentionnaires — `OK`
  6. Gestion des demandes de déménagement (`RG02`, `RG03`) — `OK`
  7. Calcul et gestion des devis (`RG08`, `RG09`, `RG14`) — `OK`
  8. Réservations et affectation des équipes sans conflit (`RG04`–`RG07`) — `OK`
  9. Suivi des prestations et transition d'état (`RG11`) — `OK`
  10. Paiements, solde et protection financière (`RG10`, `RG14`) — `OK`
  11. Dépenses, réclamations, paramètres, historique et notifications — `OK`
  12. Statistiques, tableau de bord et export de rapports — `OK`
