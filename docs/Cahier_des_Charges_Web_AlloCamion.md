# CAHIER DES CHARGES FONCTIONNEL ET TECHNIQUE
## Écosystème Web & Mobile ALLÔCAMION (Vitrine · Espace Client · App Équipe Terrain · Géolocalisation)

| Information | Détail |
| :--- | :--- |
| **Projet** | ALLÔCAMION — Système de Gestion des Services de Déménagement |
| **Modules concernés** | 1. Site Vitrine · 2. Espace Client Web · 3. Application Équipe Terrain (Chauffeurs & Manutentionnaires) · 4. Géolocalisation & Suivi GPS |
| **Système existant** | Back-Office Desktop JavaFX (Administration, Gestion, Logistique, Finances) |
| **Zone géographique** | Abidjan & Côte d’Ivoire (Devise : FCFA · Téléphones : 10 chiffres CI / `+225`) |
| **Version** | 1.3 — Cahier des charges complet & structuré |
| **Date** | 2026 |

---

## Sommaire

1. [Contexte et Objectifs du Projet](#1-contexte-et-objectifs-du-projet)
2. [Public Cible et Acteurs](#2-public-cible-et-acteurs)
3. [Périmètre Fonctionnel — Partie 1 : Site Vitrine (Accès Public)](#3-périmètre-fonctionnel--partie-1--site-vitrine-accès-public)
4. [Périmètre Fonctionnel — Partie 2 : Espace Client (Authentifié)](#4-périmètre-fonctionnel--partie-2--espace-client-authentifié)
5. [Périmètre Fonctionnel — Partie 3 : Application Équipe Terrain (Transporteurs & Manutentionnaires)](#5-périmètre-fonctionnel--partie-3--application-équipe-terrain-transporteurs--manutentionnaires)
6. [Périmètre Fonctionnel — Partie 4 : Géolocalisation & Cartographie](#6-périmètre-fonctionnel--partie-4--géolocalisation--cartographie)
7. [Architecture Globale & Flux de Synchronisation](#7-architecture-globale--flux-de-synchronisation)
8. [Règles de Gestion (RG)](#8-règles-de-gestion-rg)
9. [Modèle de Données & API REST](#9-modèle-de-données--api-rest)
10. [Exigences Non Fonctionnelles & Sécurité des Paiements](#10-exigences-non-fonctionnelles--sécurité-des-paiements)
11. [Modèle Économique, Paiements & Stratégie Marketing](#11-modèle-économique-paiements--stratégie-marketing)
12. [Phasage de Réalisation et Livrables](#12-phasage-de-réalisation-et-livrables)

---

## 1. Contexte et Objectifs du Projet

### 1.1 Contexte
L’application desktop **ALLÔCAMION (JavaFX)** couvre déjà le pilotage interne de l’entreprise (clients, demandes, devis, réservations, calendrier, suivi Kanban des prestations, véhicules, transporteurs, manutentionnaires, paiements, dépenses, réclamations et statistiques) pour quatre profils internes : *Administrateur*, *Agent de gestion*, *Responsable logistique* et *Agent financier*.

Pour offrir un service complet de bout en bout, l’écosystème doit être étendu avec :
- Un **Site Vitrine** public pour présenter l’entreprise et attirer les clients.
- Un **Espace Client Web** permettant de créer un compte, commander, localiser précisément son départ/arrivée, accepter son devis, payer et suivre son déménagement.
- Une **Application Mobile / Web App (PWA) Équipe Terrain** destinée aux **Transporteurs (chauffeurs)** et **Manutentionnaires** qui réalisent concrètement le déménagement.
- Un **système de Géolocalisation & Cartographie** reliant le client, le camion sur le terrain et le back-office.

### 1.2 Objectifs
1. **Présence digitale** : présenter clairement les services, garanties et zones d’intervention d’AllôCamion.
2. **Autonomie client** : prise de commande en ligne, localisation précise sur carte, validation de devis, paiement **Mobile Money** ou **Espèces**, et suivi en temps réel.
3. **Efficacité terrain** : doter les chauffeurs et manutentionnaires d’une app simple sur smartphone (feuille de route, navigation GPS, mise à jour du statut en 1 clic, partage de position, encaissement espèces).
4. **Localisation fiable** : palier l’adressage parfois imprécis à Abidjan grâce à la sélection de point sur carte GPS + repères de quartier, et permettre le suivi en direct du camion.
5. **Unification des données** : une seule **API REST** et une **base PostgreSQL commune** partagées entre le Site/Espace Client, l’App Terrain et le Back-Office JavaFX.

---

## 2. Public Cible et Acteurs

| Acteur | Interface utilisée | Rôle principal |
| :--- | :--- | :--- |
| **Visiteur** | Site Vitrine Web | Découvre les services, consulte les zones desservies / estimation indicative, crée un compte. |
| **Client (Particulier / Entreprise)** | Espace Client Web | Localise départ/arrivée, commande, valide son devis, choisit son paiement, suit le camion sur la carte, dépose une réclamation. |
| **Transporteur (Chauffeur)** | App Équipe Terrain (Mobile/PWA) | Consulte ses missions, lance la navigation GPS, partage la position du camion, met à jour l’avancement, confirme la livraison et l’encaissement espèces. |
| **Manutentionnaire** | App Équipe Terrain (Mobile/PWA) | Consulte son planning d’affectations, voit les détails des biens/options et les coéquipiers, gère sa disponibilité. |
| **Agent de gestion** | Back-Office JavaFX | Étudie les demandes reçues du web, établit les devis, confirme les réservations, traite les réclamations. |
| **Responsable logistique** | Back-Office JavaFX | Affecte véhicules, transporteurs et manutentionnaires (`Affectation`), suit le Kanban et la position des missions en cours. |
| **Agent financier** | Back-Office JavaFX | Valide les paiements (Mobile Money / Espèces), suit les paiements partiels et émet les reçus. |
| **Administrateur** | Back-Office JavaFX | Gère les utilisateurs, rôles, tarifs catalogue et paramètres globaux. |

---

## 3. Périmètre Fonctionnel — Partie 1 : Site Vitrine (Accès Public)

Accessible sans connexion sur smartphone et ordinateur (**Mobile-First**) :
- **Page d’accueil (Hero)** : identité visuelle AllôCamion (vert sapin, jaune/orange, logo officiel), proposition de valeur et boutons **« Commander un déménagement »** / **« Se connecter »**.
- **Nos Services** : déménagement particuliers (studios, appartements, villas), transfert d’entreprises/bureaux, emballage, démontage/montage, manutention et installation.
- **Zones desservies & Estimateur indicatif** : couverture de toutes les communes d’Abidjan (Cocody, Plateau, Marcory, Yopougon, Treichville, Koumassi, Abobo, Adjamé, Port-Bouët, Attécoubé, Bingerville, Grand-Bassam…) et intérieur du pays + estimateur rapide en FCFA selon volume/distance/options.
- **Comment ça marche (4 étapes)**, **FAQ** et **Contact direct** (téléphone, bouton **WhatsApp Business**, email).

---

## 4. Périmètre Fonctionnel — Partie 2 : Espace Client (Authentifié)

### 4.1 Compte Client (Inscription, Connexion, Profil)
- **Inscription** : type `PARTICULIER` ou `ENTREPRISE`, Nom / Raison sociale, Prénom, Téléphone (10 chiffres CI, avec/sans `+225`), Email, Adresse, Mot de passe (≥ 8 caractères).
- **Compte unifié** : directement relié à la table `clients` du Back-Office JavaFX (zéro doublon).
- **Connexion / Profil** : connexion par email ou téléphone + mot de passe, réinitialisation mot de passe, mise à jour du profil.

### 4.2 Commande de Déménagement (avec Localisation)
Formulaire guidé correspondant au modèle `DemandeDemenagement` :
1. **Localisation Départ & Arrivée** : saisie d’adresse/repère + **sélection sur carte interactive** (ou bouton *« Utiliser ma position GPS »*) enregistrant les coordonnées (`latitude`, `longitude`) et calculant automatiquement la **distance estimée (km)**.
2. **Date & Logement** : date souhaitée, type de logement, volume estimatif (m³), description des biens.
3. **Options & Remarques** : emballage, démontage/remontage, installation, étage/ascenseur, accessibilité camion.
4. **Validation** : génération d’une référence (`DEM-2026-XXXX`), statut `NOUVELLE`, notification instantanée vers JavaFX.

### 4.3 Affichage Dynamique selon l’État de la Demande

| Phase | Statut système | Ce que voit et peut faire le client |
| :--- | :--- | :--- |
| **1. Soumission** | `NOUVELLE` / `EN_ETUDE` | Récapitulatif de la commande + carte du trajet + badge *« En cours d’étude »*. Annulation possible avant acceptation du devis. |
| **2. Devis reçu** | `DEVIS_ETABLI` (`Devis.EMIS`) | Consultation du **devis détaillé en FCFA** (Transport, Manutention, Emballage, Installation, Autres frais, Total TTC, date de validité), téléchargement/impression, boutons **« Accepter »** / **« Refuser »**. |
| **3. Réservation** | `ACCEPTEE` / `Reservation` (`EN_ATTENTE` → `CONFIRMEE`) | Créneau planifié confirmé (début/fin) + accès au paiement. |
| **4. Paiement** | `Paiement` (`NON_PAYE` / `PARTIELLEMENT_PAYE` / `PAYE`) | Choix **Mobile Money** (Wave, Orange Money, MTN MoMo, Moov Money) ou **Espèces**, acompte (ex. 30 %) ou paiement intégral (100 %), téléchargement du **reçu officiel**. |
| **5. Exécution & GPS** | `Prestation` (`PLANIFIEE` → `EN_PREPARATION` → `EN_COURS` → `TERMINEE`) | **Timeline en direct** + **carte de suivi GPS temps réel du camion** (position actuelle, itinéraire et heure estimée d’arrivée) + contact rapide du chauffeur + code de validation de fin de mission. |
| **6. Clôture & SAV** | `TERMINEE` | Reçu final, historique, et bouton **« Déposer une réclamation »** (suivi `OUVERTE` → `EN_COURS` → `RESOLUE` / `REJETEE` avec commentaire de l’équipe). |

---

## 5. Périmètre Fonctionnel — Partie 3 : Application Équipe Terrain (Transporteurs & Manutentionnaires)

Application conçue en **Web App Mobile (PWA)** (installable directement sur l’écran d’accueil Android/iOS sans passer par les stores, légère et utilisable en 4G sur le terrain).

### 5.1 Authentification & Profil Terrain
- Connexion par **téléphone** + **mot de passe / code PIN** sur les comptes existants `Transporteur` (chauffeur) et `Manutentionnaire` (créés par l’administrateur/logistique dans JavaFX).
- Vérification du statut actif (`Transporteur.actif = true`, `Manutentionnaire.statut = ACTIF`).
- **Bascule de disponibilité** (`DISPONIBLE` / `INDISPONIBLE`) synchronisée avec JavaFX.

### 5.2 Mes Missions & Feuille de Route
Liste des prestations où la personne est affectée via la table `affectations` (*Aujourd’hui*, *À venir*, *Terminées*) :
- **Fiche mission complète** : référence, horaire (`dateDebut` / `dateFin`), nom & téléphone du client (bouton **Appeler** / **WhatsApp**), adresses + repères de départ et d’arrivée, type de logement, volume, liste des biens et services complémentaires (emballage, montage…).
- **Équipe & Matériel** : véhicule assigné (immatriculation, capacité) et liste des coéquipiers (chauffeur + manutentionnaires affectés sur la même réservation).

### 5.3 Navigation GPS & Exécution de la Mission (Chauffeur / Chef d’équipe)
- **Navigation GPS en 1 clic** : ouvre l’itinéraire précis (via les coordonnées GPS du client) dans **Google Maps** ou **Waze**, d’abord vers le **point de départ**, puis vers le **point d’arrivée**.
- **Progression en 1 clic** (synchronisée en temps réel avec le **Kanban JavaFX** et l’**Espace Client**, dans le respect de `RG11` sans retour arrière) :
  1. **« Je pars vers le client »** → passe la prestation à `EN_PREPARATION`.
  2. **« Déménagement démarré / En route »** → passe la prestation à `EN_COURS` et active automatiquement la **transmission de position GPS** du camion.
  3. **« Clôturer le déménagement »** → saisie du **code de confirmation client** (ou signature sur l’écran du téléphone) → passe la prestation à `TERMINEE`.
- **Encaissement Espèces sur le terrain** : si le client règle le solde en espèces à la fin, le chauffeur saisit le montant encaissé ; l’information est remontée instantanément dans le module **Paiements** pour validation par l’Agent financier.
- **Signalement d’incident** : bouton rapide pour signaler un problème terrain (*panne véhicule*, *embouteillage / retard*, *accès bloqué*, *objet endommagé*) → génère une **notification immédiate** dans le Back-Office JavaFX (Resp. logistique).

---

## 6. Périmètre Fonctionnel — Partie 4 : Géolocalisation & Cartographie

La localisation est un pilier clé en Côte d’Ivoire où les repères visuels complètent les adresses textuelles.

### 6.1 Localisation à la Commande (Côté Client)
- **Sélecteur de point sur carte interactive** (Leaflet + OpenStreetMap gratuit, ou Google Maps API) pour le **Départ** et l’**Arrivée**.
- **Bouton « Me géolocaliser »** (HTML5 Geolocation API) pour capter la position exacte du domicile/bureau actuel.
- **Champ « Repère précis »** (ex. *« Carrefour Rivera 3, 2e rue après la pharmacie, portail vert »*) stocké avec l’adresse.
- **Calcul automatique** : distance routière (km) et durée estimée (via OSRM / OpenRouteService ou Google Directions) affichées au client et à l’Agent de gestion pour faciliter l’établissement du devis.

### 6.2 Suivi Temps Réel du Camion (Aller-Collecte & Trajet-Livraison)
Dès que la prestation passe à `EN_PREPARATION` ou `EN_COURS`, l’App Équipe Terrain (du chauffeur) envoie périodiquement sa position GPS (`latitude`, `longitude`, `horodatage`) toutes les **10 à 15 secondes** à l’API.

Le client suit **les deux phases du trajet en direct sur la carte** :
1. **Phase 1 — Approche vers le point de départ (`EN_PREPARATION`)** : le client voit le camion quitter le dépôt et se rapprocher du lieu de collecte pour venir prendre ses affaires, avec le temps estimé d’arrivée (*ETA collecte*).
2. **Phase 2 — Chargement sur place** : notification d’arrivée du camion au point de départ pendant le chargement des biens.
3. **Phase 3 — Transport vers le point d’arrivée (`EN_COURS`)** : le client suit le déplacement du camion du point de départ jusqu’à la destination finale (*ETA livraison*), qu’il soit resté au départ ou qu’il attende déjà à l’arrivée (et inversement).
4. **Partage du lien de suivi** : le client peut partager un lien temporaire (ex. par WhatsApp) à un proche présent à l’autre adresse afin qu’il suive également l’arrivée du camion en temps réel.

- **Côté Back-Office JavaFX** : le Responsable logistique visualise les coordonnées et la dernière position connue des camions en mission.
- **Arrêt automatique** : le partage GPS s’arrête automatiquement dès que la prestation passe à `TERMINEE` ou `ANNULEE` (respect de la vie privée et économie de batterie).

---

## 7. Architecture Globale & Flux de Synchronisation

```mermaid
flowchart TB
    CLI["Client (Site Vitrine + Espace Client Web)"] -->|HTTPS / REST + GPS| API["Backend API REST + WebSocket"]
    TER["Équipe Terrain (App Mobile/PWA Chauffeur & Manut.)"] -->|HTTPS / REST + Stream GPS| API
    FX["Back-Office Desktop JavaFX (Admin, Gestion, Logistique, Finances)"] <-->|REST / JDBC| API
    API <--> DB[("PostgreSQL (Base de données commune)")]
    API <--> MAP["Service Cartographie / Itinéraires (OSM-OSRM ou Google Maps)"]
    API <--> PAY["Module Paiement (Simulateur Mobile Money en démo / Agrégateur en prod)"]
```

---

## 8. Règles de Gestion (RG)

### 8.1 Règles existantes maintenues (Back-Office)
- **RG04** : Une réservation est obligatoirement liée à une demande, avec `dateHeureFin > dateHeureDebut`.
- **RG05** : Seuls les véhicules disponibles peuvent être affectés à une prestation.
- **RG07** : Affectation d’équipes terrain (manutentionnaires disponibles et actifs).
- **RG08 & RG09** : Calcul automatique du total TTC d’un devis :
  $$\text{Total TTC} = \text{Transport} + \text{Manutention} + \text{Emballage} + \text{Installation} + \text{Autres frais}$$
- **RG10** : Paiements liés à une réservation (et optionnellement prestation) avec statuts `NON_PAYE`, `PARTIELLEMENT_PAYE`, `PAYE`.
- **RG11** : Avancement séquentiel d’une prestation sans retour arrière arbitraire.
- **RG12, RG13, RG14** : Contrôle d’accès par rôle (RBAC) et protection des suppressions sensibles.

### 8.2 Nouvelles règles (Web Client, App Terrain & Géolocalisation)
- **RG15 (Unicité client)** : Un email et un numéro de téléphone normalisé (10 chiffres CI) ne peuvent appartenir qu’à un seul compte client.
- **RG16 (Validation saisies)** : Téléphone CI 10 chiffres, email valide, mot de passe ≥ 8 caractères, date souhaitée ≥ date du jour.
- **RG17 (Validité devis)** : Acceptation possible uniquement si `Devis.statut = EMIS` et `dateValidite >= aujourd'hui` (sinon `EXPIRE`).
- **RG18 (Isolement des données client)** : Un client connecté n’accède qu’à ses propres dossiers.
- **RG19 (Cohérence paiement)** : Le cumul des paiements validés sur une réservation ne peut excéder le total TTC du devis accepté.
- **RG20 (Réclamation)** : Une réclamation client doit être liée à une prestation lui appartenant.
- **RG21 (Isolement des missions terrain)** : Un transporteur ou manutentionnaire ne voit que les prestations sur lesquelles il possède une `Affectation` active.
- **RG22 (Validation de clôture)** : Le passage d’une prestation à `TERMINEE` depuis l’App Terrain requiert la saisie du code de confirmation client (ou signature) et met automatiquement fin au suivi GPS.
- **RG23 (Confidentialité GPS)** : La position GPS du chauffeur n’est transmise et visible par le client que lorsque la prestation est `EN_PREPARATION` ou `EN_COURS`.
- **RG24 (Cohérence localisation)** : Toute demande web doit contenir au minimum l’adresse textuelle et les coordonnées GPS (`latitude`, `longitude`) valides de départ et d’arrivée.

---

## 9. Modèle de Données & API REST

### 9.1 Évolutions de la base PostgreSQL
Les tables existantes sont conservées et complétées par des extensions ciblées :

1. **Table `clients`** :
   - `mot_de_passe_hash` (`VARCHAR(255)`), `compte_web_actif` (`BOOLEAN`), `derniere_connexion` (`TIMESTAMP`).
2. **Table `demandes_demenagement`** :
   - `lat_depart` (`DOUBLE PRECISION`), `lng_depart` (`DOUBLE PRECISION`), `repere_depart` (`TEXT`).
   - `lat_arrivee` (`DOUBLE PRECISION`), `lng_arrivee` (`DOUBLE PRECISION`), `repere_arrivee` (`TEXT`).
   - `distance_estimee_km` (`DOUBLE PRECISION`).
3. **Table `paiements`** :
   - `operateur_mobile_money` (`VARCHAR(30)` : `WAVE`, `ORANGE_MONEY`, `MTN_MOMO`, `MOOV_MONEY`).
   - `reference_transaction` (`VARCHAR(100)`), `encaisse_par_transporteur_id` (`INTEGER`, nullable).
4. **Tables `transporteurs` & `manutentionnaires`** :
   - `mot_de_passe_hash` (`VARCHAR(255)`), `derniere_connexion` (`TIMESTAMP`).
5. **Table `prestations`** :
   - `code_confirmation_client` (`VARCHAR(6)` : code PIN remis au client pour valider la fin de mission).
6. **Nouvelle table `positions_gps`** :
   - `id`, `id_prestation`, `id_transporteur`, `latitude`, `longitude`, `vitesse_kmh`, `horodatage`.

### 9.2 Principaux Endpoints API REST

| Domaine | Méthode | Endpoint | Rôle |
| :--- | :--- | :--- | :--- |
| **Auth** | `POST` | `/api/auth/client/register` & `/login` | Inscription / connexion client (JWT) |
| **Auth** | `POST` | `/api/auth/terrain/login` | Connexion Transporteur / Manutentionnaire (JWT) |
| **Client** | `GET / POST` | `/api/client/demandes` | Lister / créer une demande (avec GPS départ/arrivée) |
| **Client** | `GET` | `/api/client/demandes/{id}` | Détail complet (demande, devis, réservation, paiement, prestation) |
| **Client** | `POST` | `/api/client/devis/{id}/accepter` \| `/refuser` | Répondre à un devis |
| **Client** | `POST` | `/api/client/paiements` | Payer en Mobile Money ou choisir Espèces |
| **Client** | `GET` | `/api/client/prestations/{id}/position` | Dernière position GPS du camion (ou WebSocket temps réel) |
| **Client** | `GET / POST` | `/api/client/reclamations` | Consulter / déposer une réclamation |
| **Terrain** | `GET` | `/api/terrain/missions` | Missions affectées au chauffeur/manutentionnaire |
| **Terrain** | `PATCH` | `/api/terrain/prestations/{id}/etat` | Avancer l’état (`EN_PREPARATION` → `EN_COURS` → `TERMINEE`) |
| **Terrain** | `POST` | `/api/terrain/prestations/{id}/position` | Envoyer la position GPS actuelle du camion |
| **Terrain** | `POST` | `/api/terrain/prestations/{id}/paiement-especes` | Déclarer un encaissement espèces sur place |
| **Terrain** | `POST` | `/api/terrain/incidents` | Signaler un incident / panne au Resp. logistique |
| **Terrain** | `PATCH` | `/api/terrain/disponibilite` | Basculer sa disponibilité (`DISPONIBLE` / `INDISPONIBLE`) |
| **Paiement** | `POST` | `/api/webhooks/paiement` | Réception sécurisée (HMAC) des confirmations Mobile Money de l’agrégateur |

---

## 10. Exigences Non Fonctionnelles & Sécurité des Paiements

### 10.1 Ergonomie, Cartographie & Performance
- **UI/UX Mobile-First** : charte graphique AllôCamion (vert sapin `#1B5E4B`, accents jaune/orange), interfaces simples et gros boutons sur l’App Terrain (utilisables facilement sur le terrain par les chauffeurs).
- **Cartographie économique** : utilisation recommandée d’**OpenStreetMap + Leaflet** (gratuit, sans quota coûteux) avec ouverture vers Google Maps / Waze pour la navigation routière du chauffeur.
- **Performance & Mode dégradé réseau (Terrain)** : chargement cible < 2 s en 4G et mise en cache locale de la fiche mission du jour sur la PWA en cas de coupure réseau temporaire.

### 10.2 Sécurité Applicative & Contrôle d’Accès
- **Chiffrement** : HTTPS (TLS) obligatoire sur l’ensemble des flux Web, Mobile et API.
- **Authentification** : hachage irréversible des mots de passe (**BCrypt** ou **Argon2**), tokens **JWT** à durée de vie limitée avec séparation stricte des rôles (`CLIENT`, `TRANSPORTEUR`, `MANUTENTIONNAIRE`, `STAFF`).
- **Protection OWASP** : requêtes SQL préparées, protection XSS/CSRF, contrôle strict de propriété sur chaque ressource (`RG18`, `RG21`).

### 10.3 Sécurité des Paiements (Mode Soutenance & Perspective Production)
1. **Mode Soutenance / Démonstration (Passerelle Mobile Money simulée)** :
   - Aucun agrégateur externe payant ni compte marchand réel n’est requis pour la présentation.
   - Le client choisit son opérateur (**Wave, Orange Money, MTN MoMo, Moov Money**), saisit son numéro (10 chiffres CI) et confirme via un **écran de validation simulé (code OTP de démo)**.
   - Le backend vérifie la cohérence du montant depuis le `Devis` accepté, génère une `reference_transaction` unique (ex. `SIM-WAVE-2026-XXXX`), met à jour le statut (`PARTIELLEMENT_PAYE` ou `PAYE`) et édite le reçu officiel.
2. **Anti-fraude côté serveur & Contrôles appliqués dès la démo** :
   - **Montant verrouillé côté serveur** : le prix à payer est toujours lu depuis le `Devis` accepté en base PostgreSQL (impossible à falsifier depuis le navigateur).
   - **Idempotence** : contrainte d’unicité sur `reference_transaction` en base empêchant tout double enregistrement.
   - **Sécurité des paiements en Espèces (Terrain)** : dès qu’un chauffeur déclare un encaissement espèces sur l’App Terrain, un reçu numérique est émis au client qui confirme avec son code PIN (`RG22`), puis l’**Agent financier** valide le rapprochement dans JavaFX.
   - **Journal d’audit immuable (`RG14`)** : toute opération financière est horodatée dans `HistoriqueAction` ; un paiement validé ne peut jamais être supprimé.
3. **Perspective de mise en production (Évolution sans refonte)** :
   - Le module paiement est conçu via une interface abstraite (`PaymentGateway`) permettant de remplacer ultérieurement le simulateur par un agrégateur réel (**CinetPay**, **Wave Business**, **PayDunya**) avec délégation 2FA/PCI-DSS, webhooks signés (HMAC) et séquestre partenaire.

### 10.4 Hébergement & Visibilité
- **Environnement de démonstration / soutenance** : Vercel / Netlify (Web Client & PWA Terrain) + Render / Railway / Supabase (API & PostgreSQL), accessible par lien direct et **QR Code**.
- **Mise en production** : nom de domaine `www.allocamion.ci` (ou `.com`), fiche **Google Business Profile**, intégration **WhatsApp Business** et réseaux sociaux.

---

## 11. Modèle Économique, Paiements & Stratégie Marketing

### 11.1 Partenariat avec des Entreprises de Déménagement
AllôCamion peut opérer soit avec sa propre flotte, soit en **partenariat avec 1 ou plusieurs entreprises de déménagement locales** (modèle « Gagnant-Gagnant ») :
- **Apport d’AllôCamion** : acquisition de clients qualifiés via le site web, mise à disposition du **Back-Office JavaFX** (gestion complète) et de l’**App Équipe Terrain** (GPS, missions, encaissement).
- **Apport du partenaire** : camions, chauffeurs et manutentionnaires expérimentés.
- **Rémunération** : **commission par prestation réalisée** (ex. **10 % à 15 %** du montant TTC) ou **abonnement mensuel** à la plateforme.
- **Stratégie de démarrage** : lancer avec **1 ou 2 entreprises pilotes fiables à Abidjan** afin de garantir une qualité de service irréprochable avant d’élargir le réseau.

### 11.2 Gestion des Flux de Paiement (Démo & Perspective Production)
- **En démonstration (soutenance)** : simulateur interne Mobile Money (**Wave, Orange Money, MTN MoMo, Moov Money**) + gestion complète des **Espèces**, sans besoin d’agrégateur externe.
- **En perspective de déploiement réel** : branchement d’un agrégateur local (**CinetPay**, **PayDunya**, **Wave Business API**) via l’interface `PaymentGateway`.
- **Sécurisation des paiements en Espèces (Acompte stratégique)** :
  - Demande d’un **acompte de 15 % à 30 % par Mobile Money** à la confirmation de la réservation.
  - Règlement du **solde (70 % à 85 %) en espèces** (ou Mobile Money) le jour J à la fin du déménagement.
  - *Bénéfice double* : supprime les fausses réservations et sécurise automatiquement la commission d’AllôCamion sans risque de recouvrement sur le cash.
- **Reversement partenaire (paiement 100 % Mobile Money)** : reversement de la part du prestataire après clôture validée (`TERMINEE` avec code de confirmation client — `RG22`).

### 11.3 Stratégie Marketing & Acquisition Client (Abidjan / CI)

| Canal | Actions concrètes | Objectif |
| :--- | :--- | :--- |
| **Apporteurs d’affaires (Prioritaire)** | Partenariats avec **agences immobilières, démarcheurs** et **magasins de meubles / électroménager** (commission ou code promo partenaire) | Capter les clients au moment exact où ils changent de logement ou achètent du gros mobilier |
| **Réseaux sociaux & WhatsApp** | Vidéos courtes **TikTok / Instagram Reels** (emballage soigné, chargement pro, démo suivi GPS en direct) + **Facebook Ads** géociblées Abidjan + bouton **WhatsApp Business** | Rassurer sur la sécurité des biens et convertir rapidement les prospects mobiles |
| **Visibilité locale & Terrain** | Fiche **Google Business Profile (Google Maps)** optimisée (*« déménagement Abidjan »*) + **flocage/bâche AllôCamion avec QR Code** sur les camions partenaires | Trafic organique gratuit et notoriété quotidienne dans les rues d’Abidjan |
| **B2B (Entreprises)** | Démarchage direct des PME/grandes entreprises (LinkedIn, visites) pour les transferts de bureaux | Paniers moyens élevés et contrats récurrents |
| **Fidélisation & Lancement** | Offre de lancement (*cartons offerts* ou *-10 % sur la 1ʳᵉ commande web*) + programme de **parrainage** | Accélérer le bouche-à-oreille |

---

## 12. Phasage de Réalisation et Livrables

| Phase | Contenu | Livrable principal |
| :--- | :--- | :--- |
| **Phase 1 — Conception** | Validation du cahier des charges complet, maquettes et schéma SQL | Ce document (v1.3) + script `schema.sql` PostgreSQL |
| **Phase 2 — Front-Office Client** | Site Vitrine + Espace Client + sélecteur de localisation sur carte | Application Web Client responsive |
| **Phase 3 — App Équipe Terrain (PWA)** | Interface mobile Chauffeur/Manutentionnaire + navigation + partage GPS | PWA Terrain installable sur mobile |
| **Phase 4 — Backend API & BDD** | API REST, Auth JWT, WebSocket GPS, intégration Mobile Money / Espèces | Serveur API connecté à PostgreSQL |
| **Phase 5 — Connexion JavaFX & Déploiement** | Branchement JavaFX sur PostgreSQL/API, tests RG04–RG24, mise en ligne | Plateforme complète en ligne + QR Codes |
