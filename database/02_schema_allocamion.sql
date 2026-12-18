-- ============================================================================
-- Script 02 : Schéma PostgreSQL complet (18 tables) - Projet AlloCamion
-- Conforme aux modèles Java dans com.allocamion.model
-- SGBD cible : PostgreSQL 17
-- À exécuter connecté sur la base : allocamion
-- ============================================================================

BEGIN;

-- ============================================================================
-- 1. RÉFÉRENTIEL ET COMPTES
-- ============================================================================

CREATE TABLE role (
    id          SERIAL PRIMARY KEY,
    nom         VARCHAR(50) NOT NULL UNIQUE,
    description TEXT
);

CREATE TABLE utilisateur (
    id                  SERIAL PRIMARY KEY,
    nom                 VARCHAR(100) NOT NULL,
    prenom              VARCHAR(100) NOT NULL,
    login               VARCHAR(80)  NOT NULL UNIQUE,
    mot_de_passe        VARCHAR(255) NOT NULL, -- Hash PBKDF2WithHmacSHA256 (~90 car.)
    email               VARCHAR(150),
    telephone           VARCHAR(30),
    id_role             INTEGER      NOT NULL REFERENCES role(id) ON DELETE RESTRICT,
    actif               BOOLEAN      NOT NULL DEFAULT TRUE,
    date_creation       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    derniere_connexion  TIMESTAMP
);

CREATE TABLE parametre (
    id          SERIAL PRIMARY KEY,
    cle         VARCHAR(100) NOT NULL UNIQUE,
    valeur      TEXT,
    description TEXT
);

-- ============================================================================
-- 2. CLIENTS ET RESSOURCES
-- ============================================================================

CREATE TABLE client (
    id               SERIAL PRIMARY KEY, -- RG01
    nom              VARCHAR(100) NOT NULL,
    prenom           VARCHAR(100),       -- Optionnel pour les clients ENTREPRISE
    telephone        VARCHAR(30)  NOT NULL,
    email            VARCHAR(150),
    adresse          TEXT,
    type_client      VARCHAR(30)  NOT NULL
        CONSTRAINT chk_client_type CHECK (type_client IN ('PARTICULIER', 'ENTREPRISE')),
    date_inscription DATE         NOT NULL DEFAULT CURRENT_DATE
);

-- Email unique uniquement s'il est renseigné (non NULL et non vide)
CREATE UNIQUE INDEX uq_client_email
    ON client (email)
    WHERE email IS NOT NULL AND btrim(email) <> '';

CREATE TABLE transporteur (
    id                           SERIAL PRIMARY KEY,
    nom                          VARCHAR(100) NOT NULL,
    prenom                       VARCHAR(100), -- Optionnel si raison sociale
    telephone                    VARCHAR(30)  NOT NULL,
    adresse                      TEXT,
    numero_permis                VARCHAR(60),
    informations_professionnelles TEXT,
    disponibilite                VARCHAR(30)  NOT NULL DEFAULT 'DISPONIBLE'
        CONSTRAINT chk_transporteur_disponibilite CHECK (disponibilite IN ('DISPONIBLE', 'INDISPONIBLE')),
    actif                        BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE vehicule (
    id                  SERIAL PRIMARY KEY,
    immatriculation     VARCHAR(30)    NOT NULL UNIQUE,
    marque              VARCHAR(80)    NOT NULL,
    modele              VARCHAR(80)    NOT NULL,
    type_vehicule       VARCHAR(30)    NOT NULL
        CONSTRAINT chk_vehicule_type CHECK (type_vehicule IN ('CAMIONNETTE', 'CAMION', 'FOURGON', 'POIDS_LOURD')),
    capacite_chargement NUMERIC(10, 2) NOT NULL
        CONSTRAINT chk_vehicule_capacite CHECK (capacite_chargement > 0),
    id_transporteur     INTEGER        NOT NULL REFERENCES transporteur(id) ON DELETE RESTRICT,
    etat                VARCHAR(30)    NOT NULL DEFAULT 'BON'
        CONSTRAINT chk_vehicule_etat CHECK (etat IN ('BON', 'A_REVISER', 'EN_PANNE')),
    disponible          BOOLEAN        NOT NULL DEFAULT TRUE
);

CREATE TABLE manutentionnaire (
    id          SERIAL PRIMARY KEY,
    nom         VARCHAR(100) NOT NULL,
    prenom      VARCHAR(100) NOT NULL,
    telephone   VARCHAR(30)  NOT NULL,
    adresse     TEXT,
    competences TEXT,
    disponible  BOOLEAN      NOT NULL DEFAULT TRUE,
    statut      VARCHAR(30)  NOT NULL DEFAULT 'ACTIF'
        CONSTRAINT chk_manutentionnaire_statut CHECK (statut IN ('ACTIF', 'INACTIF'))
);

-- ============================================================================
-- 3. DEMANDES, PLANIFICATION, PRESTATIONS
-- ============================================================================

CREATE TABLE demande_demenagement (
    id                       SERIAL PRIMARY KEY,
    reference                VARCHAR(50)    NOT NULL UNIQUE,
    id_client                INTEGER        NOT NULL REFERENCES client(id) ON DELETE RESTRICT, -- RG02
    adresse_depart           TEXT           NOT NULL, -- RG03
    adresse_arrivee          TEXT           NOT NULL, -- RG03
    date_souhaitee           DATE,
    type_logement            VARCHAR(80),
    description_biens        TEXT,
    volume_estimatif         NUMERIC(10, 2)
        CONSTRAINT chk_demande_volume CHECK (volume_estimatif IS NULL OR volume_estimatif >= 0),
    services_complementaires TEXT,
    observations             TEXT,
    statut                   VARCHAR(30)    NOT NULL DEFAULT 'NOUVELLE'
        CONSTRAINT chk_demande_statut CHECK (
            statut IN ('NOUVELLE', 'EN_ETUDE', 'DEVIS_ETABLI', 'ACCEPTEE', 'REFUSEE', 'ANNULEE')
        ),
    date_creation            TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE reservation (
    id               SERIAL PRIMARY KEY,
    reference        VARCHAR(50) NOT NULL UNIQUE,
    id_demande       INTEGER     NOT NULL REFERENCES demande_demenagement(id) ON DELETE RESTRICT, -- RG04
    date_heure_debut TIMESTAMP   NOT NULL,
    date_heure_fin   TIMESTAMP   NOT NULL,
    statut           VARCHAR(30) NOT NULL DEFAULT 'EN_ATTENTE'
        CONSTRAINT chk_reservation_statut CHECK (statut IN ('EN_ATTENTE', 'CONFIRMEE', 'ANNULEE')),
    date_creation    TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_reservation_dates CHECK (date_heure_fin > date_heure_debut)
);

-- Note (Point 1 à valider avec ESSANE) :
-- id_ressource référence dynamiquement vehicule, transporteur ou manutentionnaire
-- selon type_ressource (contrôle d'intégrité assuré par la couche service).
CREATE TABLE affectation (
    id               SERIAL PRIMARY KEY,
    id_reservation   INTEGER     NOT NULL REFERENCES reservation(id) ON DELETE RESTRICT,
    type_ressource   VARCHAR(30) NOT NULL
        CONSTRAINT chk_affectation_type CHECK (type_ressource IN ('VEHICULE', 'TRANSPORTEUR', 'MANUTENTIONNAIRE')),
    id_ressource     INTEGER     NOT NULL,
    date_heure_debut TIMESTAMP   NOT NULL,
    date_heure_fin   TIMESTAMP   NOT NULL,
    date_affectation TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_affectation_dates CHECK (date_heure_fin > date_heure_debut)
);

CREATE TABLE prestation (
    id             SERIAL PRIMARY KEY,
    id_client      INTEGER     NOT NULL REFERENCES client(id) ON DELETE RESTRICT,
    id_reservation INTEGER     NOT NULL REFERENCES reservation(id) ON DELETE RESTRICT,
    id_vehicule    INTEGER     NOT NULL REFERENCES vehicule(id) ON DELETE RESTRICT,
    date_debut     TIMESTAMP   NOT NULL,
    date_fin       TIMESTAMP,
    etat           VARCHAR(30) NOT NULL DEFAULT 'PLANIFIEE'
        CONSTRAINT chk_prestation_etat CHECK (
            etat IN ('PLANIFIEE', 'EN_PREPARATION', 'EN_COURS', 'TERMINEE', 'ANNULEE')
        ),
    observations   TEXT,
    CONSTRAINT chk_prestation_dates CHECK (date_fin IS NULL OR date_fin >= date_debut)
);

-- ============================================================================
-- 4. FINANCES
-- ============================================================================

CREATE TABLE devis (
    id                SERIAL PRIMARY KEY,
    reference         VARCHAR(50)    NOT NULL UNIQUE, -- RG08
    id_client         INTEGER        NOT NULL REFERENCES client(id) ON DELETE RESTRICT,
    id_demande        INTEGER        NOT NULL REFERENCES demande_demenagement(id) ON DELETE RESTRICT,
    cout_transport    NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (cout_transport >= 0),
    cout_manutention  NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (cout_manutention >= 0),
    cout_emballage    NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (cout_emballage >= 0),
    cout_installation NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (cout_installation >= 0),
    autres_frais      NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (autres_frais >= 0),
    montant_total     NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (montant_total >= 0),
    date_emission     DATE           NOT NULL DEFAULT CURRENT_DATE,
    date_validite     DATE,
    statut            VARCHAR(30)    NOT NULL DEFAULT 'BROUILLON'
        CONSTRAINT chk_devis_statut CHECK (statut IN ('BROUILLON', 'EMIS', 'ACCEPTE', 'REFUSE', 'EXPIRE'))
);

CREATE TABLE detail_devis (
    id            SERIAL PRIMARY KEY,
    id_devis      INTEGER        NOT NULL REFERENCES devis(id) ON DELETE CASCADE,
    designation   VARCHAR(255)   NOT NULL,
    quantite      INTEGER        NOT NULL CHECK (quantite > 0),
    prix_unitaire NUMERIC(12, 2) NOT NULL CHECK (prix_unitaire >= 0),
    montant       NUMERIC(12, 2) NOT NULL CHECK (montant >= 0)
);

CREATE TABLE paiement (
    id             SERIAL PRIMARY KEY,
    reference      VARCHAR(50)    NOT NULL UNIQUE,
    id_client      INTEGER        NOT NULL REFERENCES client(id) ON DELETE RESTRICT,
    id_reservation INTEGER        NOT NULL REFERENCES reservation(id) ON DELETE RESTRICT,
    id_prestation  INTEGER        REFERENCES prestation(id) ON DELETE RESTRICT, -- Nullable (RG10)
    montant_paye   NUMERIC(12, 2) NOT NULL CHECK (montant_paye > 0),
    date_paiement  DATE           NOT NULL DEFAULT CURRENT_DATE,
    mode_paiement  VARCHAR(30)    NOT NULL
        CONSTRAINT chk_paiement_mode CHECK (mode_paiement IN ('ESPECES', 'VIREMENT', 'CHEQUE', 'MOBILE_MONEY')),
    statut         VARCHAR(30)    NOT NULL DEFAULT 'PAYE'
        CONSTRAINT chk_paiement_statut CHECK (statut IN ('NON_PAYE', 'PARTIELLEMENT_PAYE', 'PAYE'))
);

CREATE TABLE depense (
    id             SERIAL PRIMARY KEY,
    libelle        VARCHAR(200)   NOT NULL,
    montant        NUMERIC(12, 2) NOT NULL CHECK (montant >= 0),
    date_depense   DATE           NOT NULL DEFAULT CURRENT_DATE,
    categorie      VARCHAR(80),
    id_prestation  INTEGER        REFERENCES prestation(id) ON DELETE RESTRICT, -- Nullable
    id_utilisateur INTEGER        NOT NULL REFERENCES utilisateur(id) ON DELETE RESTRICT
);

-- ============================================================================
-- 5. SUIVI ET SYSTÈME
-- ============================================================================

CREATE TABLE reclamation (
    id                     SERIAL PRIMARY KEY,
    reference              VARCHAR(50) NOT NULL UNIQUE,
    id_client              INTEGER     NOT NULL REFERENCES client(id) ON DELETE RESTRICT,
    id_prestation          INTEGER     NOT NULL REFERENCES prestation(id) ON DELETE RESTRICT,
    description            TEXT        NOT NULL,
    date_enregistrement      DATE        NOT NULL DEFAULT CURRENT_DATE,
    statut                 VARCHAR(30) NOT NULL DEFAULT 'OUVERTE'
        CONSTRAINT chk_reclamation_statut CHECK (statut IN ('OUVERTE', 'EN_COURS', 'RESOLUE', 'REJETEE')),
    commentaire_traitement TEXT
);

CREATE TABLE historique_action (
    id               SERIAL PRIMARY KEY,
    id_utilisateur   INTEGER      NOT NULL REFERENCES utilisateur(id) ON DELETE RESTRICT,
    action           VARCHAR(100) NOT NULL,
    entite_concernee VARCHAR(80)  NOT NULL,
    id_entite        INTEGER      NOT NULL,
    details          TEXT,
    date_action      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE notification (
    id            SERIAL PRIMARY KEY,
    id_utilisateur INTEGER      NOT NULL REFERENCES utilisateur(id) ON DELETE RESTRICT,
    titre         VARCHAR(150) NOT NULL,
    message       TEXT         NOT NULL,
    lue           BOOLEAN      NOT NULL DEFAULT FALSE,
    date_creation TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- ============================================================================
-- 6. INDEX (Clés étrangères, recherches clients, conflits RG06/RG07)
-- ============================================================================

CREATE INDEX idx_utilisateur_id_role          ON utilisateur (id_role);
CREATE INDEX idx_vehicule_id_transporteur     ON vehicule (id_transporteur);
CREATE INDEX idx_demande_id_client            ON demande_demenagement (id_client);
CREATE INDEX idx_reservation_id_demande       ON reservation (id_demande);
CREATE INDEX idx_affectation_id_reservation   ON affectation (id_reservation);
CREATE INDEX idx_prestation_id_client         ON prestation (id_client);
CREATE INDEX idx_prestation_id_reservation    ON prestation (id_reservation);
CREATE INDEX idx_prestation_id_vehicule       ON prestation (id_vehicule);
CREATE INDEX idx_devis_id_client              ON devis (id_client);
CREATE INDEX idx_devis_id_demande             ON devis (id_demande);
CREATE INDEX idx_detail_devis_id_devis        ON detail_devis (id_devis);
CREATE INDEX idx_paiement_id_client           ON paiement (id_client);
CREATE INDEX idx_paiement_id_reservation      ON paiement (id_reservation);
CREATE INDEX idx_paiement_id_prestation       ON paiement (id_prestation);
CREATE INDEX idx_depense_id_prestation        ON depense (id_prestation);
CREATE INDEX idx_depense_id_utilisateur       ON depense (id_utilisateur);
CREATE INDEX idx_reclamation_id_client        ON reclamation (id_client);
CREATE INDEX idx_reclamation_id_prestation    ON reclamation (id_prestation);
CREATE INDEX idx_historique_id_utilisateur    ON historique_action (id_utilisateur);
CREATE INDEX idx_notification_id_utilisateur  ON notification (id_utilisateur);

CREATE INDEX idx_client_nom                   ON client (nom);
CREATE INDEX idx_client_telephone             ON client (telephone);
CREATE INDEX idx_affectation_conflit          ON affectation (type_ressource, id_ressource, date_heure_debut, date_heure_fin);

COMMIT;
