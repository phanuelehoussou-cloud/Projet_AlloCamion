<div align="center">

#   AllôCamion

**Application Desktop de gestion des services de déménagement**

*Gérez vos déménagements en toute simplicité.*

Projet académique Java · GROUPE 4 · Licence 2 Computer Science · Côte d’Ivoire

</div>

---

##  Présentation

Déménager demande beaucoup d'organisation : trouver un véhicule adapté, mobiliser des manutentionnaires, transporter les meubles et les installer. En Côte d'Ivoire, particuliers et entreprises peinent à identifier des prestataires disponibles, comparer les tarifs et organiser leurs opérations.

**AllôCamion** est une application Desktop qui centralise la gestion des demandes de déménagement, des clients, des transporteurs, des véhicules, des équipes de manutention, des réservations, des devis et des paiements. Elle permet de suivre chaque prestation de son enregistrement jusqu'à sa réalisation.

> **Problématique :** comment faciliter et centraliser la gestion des prestations de déménagement tout en améliorant le suivi des clients, des véhicules, des réservations et des interventions ?

##   Objectifs

**Objectif général :** concevoir et développer une application Desktop qui optimise la gestion administrative et opérationnelle des services de déménagement.

- Centraliser les informations relatives aux clients
- Enregistrer et gérer les demandes de déménagement
- Gérer les transporteurs et leurs véhicules
- Organiser les équipes de manutention
- Planifier les opérations
- Établir et gérer les devis
- Assurer le suivi des paiements
- Suivre l'état d'avancement des prestations
- Produire des statistiques et des rapports de gestion

##  Utilisateurs

| Rôle | Responsabilités |
|---|---|
| **Administrateur** | Comptes utilisateurs, rôles et permissions, statistiques générales, paramètres, supervision |
| **Agent de gestion** | Clients, demandes, devis, réservations, organisation des prestations, dossiers clients |
| **Responsable logistique** | Véhicules, transporteurs, manutentionnaires, affectation des ressources, disponibilités, suivi des interventions |
| **Agent financier** | Paiements, montants facturés, soldes, dépenses éventuelles, rapports financiers |

> La séparation exacte des rôles et des permissions doit être validée par l'équipe.

##  Fonctionnalités

L'application comprend 13 modules :

1. **Authentification et gestion des utilisateurs** : connexion, déconnexion, rôles, mot de passe, autorisations
2. **Tableau de bord** : clients, demandes, réservations confirmées, déménagements en cours, prestations terminées, véhicules disponibles, chiffre d'affaires, dernières opérations
3. **Clients** : ajout, modification, profil, recherche, historique des déménagements
4. **Transporteurs** : ajout, modification, profil, activation/désactivation, prestations
5. **Véhicules** : ajout, modification, recherche, déclaration d'indisponibilité, historique d'utilisation
6. **Manutentionnaires** : ajout, modification, disponibilité, affectation à une prestation
7. **Demandes de déménagement** *(module central)* : statuts *Nouvelle, En étude, Devis établi, Acceptée, Refusée, Annulée*
8. **Réservations et planification** : date et heure, affectation du véhicule, du transporteur et des manutentionnaires, vérification des disponibilités, calendrier des opérations
9. **Devis** : calcul automatique du montant total (transport, manutention, emballage, installation, autres frais)
10. **Paiements** : espèces, virement, chèque, Mobile Money (saisie manuelle) ; statuts *Non payé, Partiellement payé, Payé*
11. **Suivi des prestations** : *Planifiée, En préparation, En cours, Terminée, Annulée*
12. **Réclamations** : enregistrement et traitement des problèmes signalés par les clients
13. **Statistiques et rapports** : consultables et imprimables

### Parcours d'une opération

```
Client → Demande → Devis → Réservation → Affectation des ressources → Prestation → Paiement
```

### Hors périmètre de la version 1

Application mobile (Android/iOS), site web public, réservation en ligne, géolocalisation GPS en temps réel, intelligence artificielle d'estimation des volumes, paiement mobile intégré.

##  Architecture et technologies

| Couche | Technologie |
|---|---|
| Présentation | **JavaFX** |
| Logique métier | **Java SE** |
| Accès aux données | Classes **DAO** avec **JDBC** |
| Stockage | **PostgreSQL** (administration via pgAdmin) |

- **Maquettes :** Figma (25 interfaces prévues)
- **Versionnement :** GitHub
- **Déploiement :** application de bureau installée et hébergée en local (On Premise)
- **Capacité visée :** plus de 1 000 utilisateurs

##  Règles de gestion principales

- Identifiant unique pour chaque client et référence unique pour chaque devis
- Une demande est liée à un client existant et comporte une adresse de départ et une d'arrivée
- Aucune réservation sans demande correspondante
- Un véhicule indisponible ou déjà engagé sur la même période ne peut pas être affecté
- Un manutentionnaire ne peut pas être sur deux prestations simultanées
- Le total d'un devis est la somme de ses éléments
- Chaque paiement est lié à une réservation ou une prestation
- Accès limité selon le rôle ; suppression des données sensibles contrôlée ; données financières protégées

##  Charte graphique

| Élément | Choix |
|---|---|
| Polices | Poppins (titres), Inter (texte) |
| Titres / sous-titres | `#17524E` / `#226C65` |
| Autres couleurs | `#EBF7F5`, `#FDE9A0`, `#D2955A` |
| Fenêtre de référence | 1366 × 768 px, menu latéral à gauche |

##  Lancer le projet

1. Installer **JDK 17**, **Maven** et **PostgreSQL**.
2. Exécuter dans l'ordre les scripts du dossier `database/` : `01_create_database.sql`, `02_schema_allocamion.sql`, puis `03_seed_referentiel.sql`.
3. Double-cliquer sur `lancer_allocamion.bat` (Windows), ou ouvrir le projet dans VS Code et le lancer depuis l'éditeur.

Plus de détails sur la base de données : `database/README_BDD.md`.

##  Structure du projet

```
Projet_AlloCamion/
├── src/
│   ├── main/java/        # Code source Java
│   ├── main/resources/   # Ressources (polices, images, styles)
│   └── test/java/        # Tests
├── database/             # Scripts SQL, sauvegarde (allocamion_backup.dump), README_BDD.md
├── docs/                 # DOCUMENTATION_BACKEND.md
├── lancer_allocamion.bat # Lancement de l'application
├── pom.xml               # Configuration Maven
└── README.md
```

##  Tests prévus

Connexion, clients, véhicules, disponibilités, demandes, réservations, affectation des équipes, devis, paiements, cohérence des données, droits d'accès et gestion des erreurs.

##  Perspectives

- Applications mobiles Android et iOS, site de réservation en ligne
- Géolocalisation des véhicules, espace client à distance
- Estimation des volumes par photo (IA)
- Intégration de Wave et Orange Money
- Stockage temporaire, montage et installation de meubles

## ‍ Équipe : GROUPE 4

| Membre | Rôle |
|---|---|
| *GODE Epiphanie* | *Cheffe de Projet* |
| *KADJO Timothee* | *designer* |
| *EZOUA Christ* | *Front-end dev* |
| *ESSANE Jean-Noel* | *back-end dev* |
| *EHOUSSOU Phanuel* | *back-end dev* |

Projet réalisé dans le cadre du cours de développement Java, Licence 2 Computer Science.

---

<div align="center"><i>AllôCamion — Votre déménagement, notre mission.</i></div>