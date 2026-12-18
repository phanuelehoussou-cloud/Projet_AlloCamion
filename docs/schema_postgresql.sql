-- ============================================================================
-- ALLÔCAMION — Schéma PostgreSQL Complet (Back-Office JavaFX + Web + Terrain + GPS)
-- Conforme au Cahier des Charges v1.3 (Règles RG04 à RG24)
-- ============================================================================

CREATE TABLE IF NOT EXISTS roles (
    id              SERIAL PRIMARY KEY,
    nom             VARCHAR(60) NOT NULL UNIQUE,
    description     TEXT
);

CREATE TABLE IF NOT EXISTS utilisateurs (
    id                  SERIAL PRIMARY KEY,
    nom                 VARCHAR(100) NOT NULL,
    prenom              VARCHAR(100) NOT NULL,
    login               VARCHAR(80) NOT NULL UNIQUE,
    mot_de_passe_hash   VARCHAR(255) NOT NULL,
    email               VARCHAR(150) NOT NULL UNIQUE,
    telephone           VARCHAR(20) NOT NULL,
    id_role             INTEGER NOT NULL REFERENCES roles(id),
    actif               BOOLEAN NOT NULL DEFAULT TRUE,
    date_creation       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    derniere_connexion  TIMESTAMP
);

-- Table unifiée Clients (Back-Office JavaFX + Espace Client Web - RG15/RG16)
CREATE TABLE IF NOT EXISTS clients (
    id                  SERIAL PRIMARY KEY,
    nom                 VARCHAR(120) NOT NULL,
    prenom              VARCHAR(100) DEFAULT '',
    telephone           VARCHAR(20) NOT NULL UNIQUE,
    email               VARCHAR(150) NOT NULL UNIQUE,
    adresse             TEXT NOT NULL,
    type_client         VARCHAR(20) NOT NULL CHECK (type_client IN ('PARTICULIER', 'ENTREPRISE')),
    date_inscription    DATE NOT NULL DEFAULT CURRENT_DATE,
    mot_de_passe_hash   VARCHAR(255),
    compte_web_actif    BOOLEAN NOT NULL DEFAULT TRUE,
    derniere_connexion  TIMESTAMP
);

-- Transporteurs / Chauffeurs (Back-Office + App Équipe Terrain)
CREATE TABLE IF NOT EXISTS transporteurs (
    id                            SERIAL PRIMARY KEY,
    nom                           VARCHAR(100) NOT NULL,
    prenom                        VARCHAR(100) DEFAULT '',
    telephone                     VARCHAR(20) NOT NULL UNIQUE,
    adresse                       TEXT,
    numero_permis                 VARCHAR(60) NOT NULL UNIQUE,
    informations_professionnelles TEXT,
    disponibilite                 VARCHAR(20) NOT NULL DEFAULT 'DISPONIBLE'
                                  CHECK (disponibilite IN ('DISPONIBLE', 'INDISPONIBLE')),
    actif                         BOOLEAN NOT NULL DEFAULT TRUE,
    mot_de_passe_hash             VARCHAR(255),
    derniere_connexion            TIMESTAMP
);

CREATE TABLE IF NOT EXISTS vehicules (
    id                SERIAL PRIMARY KEY,
    immatriculation   VARCHAR(25) NOT NULL UNIQUE,
    marque            VARCHAR(80) NOT NULL,
    modele            VARCHAR(80) NOT NULL,
    type_vehicule     VARCHAR(30) NOT NULL CHECK (type_vehicule IN ('CAMIONNETTE', 'FOURGON', 'CAMION', 'POIDS_LOURD')),
    capacite_m3       DOUBLE PRECISION NOT NULL CHECK (capacite_m3 > 0),
    id_transporteur   INTEGER REFERENCES transporteurs(id),
    etat              VARCHAR(20) NOT NULL DEFAULT 'BON' CHECK (etat IN ('BON', 'A_REVISER', 'EN_PANNE')),
    disponible        BOOLEAN NOT NULL DEFAULT TRUE
);

-- Manutentionnaires (Back-Office + App Équipe Terrain)
CREATE TABLE IF NOT EXISTS manutentionnaires (
    id                  SERIAL PRIMARY KEY,
    nom                 VARCHAR(100) NOT NULL,
    prenom              VARCHAR(100) NOT NULL,
    telephone           VARCHAR(20) NOT NULL UNIQUE,
    adresse             TEXT,
    competences         TEXT,
    disponible          BOOLEAN NOT NULL DEFAULT TRUE,
    statut              VARCHAR(20) NOT NULL DEFAULT 'ACTIF' CHECK (statut IN ('ACTIF', 'INACTIF')),
    mot_de_passe_hash   VARCHAR(255),
    derniere_connexion  TIMESTAMP
);

-- Demandes de déménagement avec coordonnées GPS Départ/Arrivée (RG24)
CREATE TABLE IF NOT EXISTS demandes_demenagement (
    id                       SERIAL PRIMARY KEY,
    reference                VARCHAR(40) NOT NULL UNIQUE,
    id_client                INTEGER NOT NULL REFERENCES clients(id),
    adresse_depart           TEXT NOT NULL,
    lat_depart               DOUBLE PRECISION,
    lng_depart               DOUBLE PRECISION,
    repere_depart            TEXT,
    adresse_arrivee          TEXT NOT NULL,
    lat_arrivee              DOUBLE PRECISION,
    lng_arrivee              DOUBLE PRECISION,
    repere_arrivee           TEXT,
    distance_estimee_km      DOUBLE PRECISION,
    date_souhaitee           DATE NOT NULL,
    type_logement            VARCHAR(80),
    description_biens        TEXT,
    volume_estimatif         DOUBLE PRECISION DEFAULT 0 CHECK (volume_estimatif >= 0),
    services_complementaires TEXT,
    observations             TEXT,
    statut                   VARCHAR(25) NOT NULL DEFAULT 'NOUVELLE'
                             CHECK (statut IN ('NOUVELLE', 'EN_ETUDE', 'DEVIS_ETABLI', 'ACCEPTEE', 'REFUSEE', 'ANNULEE')),
    date_creation            TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Devis (RG08, RG09, RG17)
CREATE TABLE IF NOT EXISTS devis (
    id                SERIAL PRIMARY KEY,
    reference         VARCHAR(40) NOT NULL UNIQUE,
    id_client         INTEGER NOT NULL REFERENCES clients(id),
    id_demande        INTEGER NOT NULL REFERENCES demandes_demenagement(id),
    cout_transport    DOUBLE PRECISION NOT NULL DEFAULT 0 CHECK (cout_transport >= 0),
    cout_manutention  DOUBLE PRECISION NOT NULL DEFAULT 0 CHECK (cout_manutention >= 0),
    cout_emballage    DOUBLE PRECISION NOT NULL DEFAULT 0 CHECK (cout_emballage >= 0),
    cout_installation DOUBLE PRECISION NOT NULL DEFAULT 0 CHECK (cout_installation >= 0),
    autres_frais      DOUBLE PRECISION NOT NULL DEFAULT 0 CHECK (autres_frais >= 0),
    montant_total     DOUBLE PRECISION NOT NULL CHECK (montant_total >= 0),
    date_emission     DATE NOT NULL DEFAULT CURRENT_DATE,
    date_validite     DATE NOT NULL,
    statut            VARCHAR(20) NOT NULL DEFAULT 'BROUILLON'
                      CHECK (statut IN ('BROUILLON', 'EMIS', 'ACCEPTE', 'REFUSE', 'EXPIRE'))
);

CREATE TABLE IF NOT EXISTS details_devis (
    id            SERIAL PRIMARY KEY,
    id_devis      INTEGER NOT NULL REFERENCES devis(id) ON DELETE CASCADE,
    designation   VARCHAR(200) NOT NULL,
    quantite      INTEGER NOT NULL CHECK (quantite > 0),
    prix_unitaire DOUBLE PRECISION NOT NULL CHECK (prix_unitaire >= 0),
    sous_total    DOUBLE PRECISION NOT NULL CHECK (sous_total >= 0)
);

-- Réservations (RG04)
CREATE TABLE IF NOT EXISTS reservations (
    id               SERIAL PRIMARY KEY,
    reference        VARCHAR(40) NOT NULL UNIQUE,
    id_demande       INTEGER NOT NULL REFERENCES demandes_demenagement(id),
    date_heure_debut TIMESTAMP NOT NULL,
    date_heure_fin   TIMESTAMP NOT NULL,
    statut           VARCHAR(20) NOT NULL DEFAULT 'EN_ATTENTE'
                     CHECK (statut IN ('EN_ATTENTE', 'CONFIRMEE', 'ANNULEE')),
    date_creation    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_res_dates CHECK (date_heure_fin > date_heure_debut)
);

-- Affectations ressources (RG05, RG07, RG21)
CREATE TABLE IF NOT EXISTS affectations (
    id               SERIAL PRIMARY KEY,
    id_reservation   INTEGER NOT NULL REFERENCES reservations(id) ON DELETE CASCADE,
    type_ressource   VARCHAR(25) NOT NULL CHECK (type_ressource IN ('VEHICULE', 'TRANSPORTEUR', 'MANUTENTIONNAIRE')),
    id_ressource     INTEGER NOT NULL,
    date_heure_debut TIMESTAMP NOT NULL,
    date_heure_fin   TIMESTAMP NOT NULL,
    date_affectation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Prestations & Suivi Kanban (RG11, RG22)
CREATE TABLE IF NOT EXISTS prestations (
    id                       SERIAL PRIMARY KEY,
    id_client                INTEGER NOT NULL REFERENCES clients(id),
    id_reservation           INTEGER NOT NULL REFERENCES reservations(id),
    id_vehicule              INTEGER NOT NULL REFERENCES vehicules(id),
    date_debut               TIMESTAMP NOT NULL,
    date_fin                 TIMESTAMP NOT NULL,
    etat                     VARCHAR(20) NOT NULL DEFAULT 'PLANIFIEE'
                             CHECK (etat IN ('PLANIFIEE', 'EN_PREPARATION', 'EN_COURS', 'TERMINEE', 'ANNULEE')),
    observations             TEXT,
    code_confirmation_client VARCHAR(6) NOT NULL DEFAULT '482910'
);

-- Suivi GPS Temps Réel (RG23)
CREATE TABLE IF NOT EXISTS positions_gps (
    id               SERIAL PRIMARY KEY,
    id_prestation    INTEGER NOT NULL REFERENCES prestations(id) ON DELETE CASCADE,
    id_transporteur  INTEGER NOT NULL REFERENCES transporteurs(id),
    latitude         DOUBLE PRECISION NOT NULL,
    longitude        DOUBLE PRECISION NOT NULL,
    vitesse_kmh      DOUBLE PRECISION DEFAULT 0,
    phase_trajet     VARCHAR(25) NOT NULL DEFAULT 'EN_COURS'
                     CHECK (phase_trajet IN ('APPROCHE_DEPART', 'CHARGEMENT', 'EN_ROUTE_ARRIVEE')),
    horodatage       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Paiements (Mobile Money + Espèces - RG10, RG14, RG19)
CREATE TABLE IF NOT EXISTS paiements (
    id                           SERIAL PRIMARY KEY,
    reference                    VARCHAR(40) NOT NULL UNIQUE,
    id_client                    INTEGER NOT NULL REFERENCES clients(id),
    id_reservation               INTEGER NOT NULL REFERENCES reservations(id),
    id_prestation                INTEGER REFERENCES prestations(id),
    montant_paye                 DOUBLE PRECISION NOT NULL CHECK (montant_paye > 0),
    date_paiement                DATE NOT NULL DEFAULT CURRENT_DATE,
    mode_paiement                VARCHAR(20) NOT NULL CHECK (mode_paiement IN ('ESPECES', 'VIREMENT', 'CHEQUE', 'MOBILE_MONEY')),
    operateur_mobile_money       VARCHAR(30) CHECK (operateur_mobile_money IN ('WAVE', 'ORANGE_MONEY', 'MTN_MOMO', 'MOOV_MONEY')),
    reference_transaction        VARCHAR(100) UNIQUE,
    encaisse_par_transporteur_id INTEGER REFERENCES transporteurs(id),
    statut                       VARCHAR(25) NOT NULL DEFAULT 'NON_PAYE'
                                 CHECK (statut IN ('NON_PAYE', 'PARTIELLEMENT_PAYE', 'PAYE'))
);

CREATE TABLE IF NOT EXISTS depenses (
    id             SERIAL PRIMARY KEY,
    libelle        VARCHAR(200) NOT NULL,
    montant        DOUBLE PRECISION NOT NULL CHECK (montant > 0),
    date_depense   DATE NOT NULL DEFAULT CURRENT_DATE,
    categorie      VARCHAR(80) NOT NULL,
    id_prestation  INTEGER REFERENCES prestations(id),
    id_utilisateur INTEGER NOT NULL REFERENCES utilisateurs(id)
);

-- Réclamations SAV (RG20)
CREATE TABLE IF NOT EXISTS reclamations (
    id                     SERIAL PRIMARY KEY,
    reference              VARCHAR(40) NOT NULL UNIQUE,
    id_client              INTEGER NOT NULL REFERENCES clients(id),
    id_prestation          INTEGER NOT NULL REFERENCES prestations(id),
    description            TEXT NOT NULL,
    date_enregistrement    DATE NOT NULL DEFAULT CURRENT_DATE,
    statut                 VARCHAR(20) NOT NULL DEFAULT 'OUVERTE'
                           CHECK (statut IN ('OUVERTE', 'EN_COURS', 'RESOLUE', 'REJETEE')),
    commentaire_traitement TEXT
);

CREATE TABLE IF NOT EXISTS notifications (
    id              SERIAL PRIMARY KEY,
    id_utilisateur  INTEGER REFERENCES utilisateurs(id),
    titre           VARCHAR(150) NOT NULL,
    message         TEXT NOT NULL,
    lue             BOOLEAN NOT NULL DEFAULT FALSE,
    date_creation   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS historique_actions (
    id              SERIAL PRIMARY KEY,
    id_utilisateur  INTEGER REFERENCES utilisateurs(id),
    action          VARCHAR(60) NOT NULL,
    entite          VARCHAR(80) NOT NULL,
    id_entite       INTEGER NOT NULL,
    details         TEXT,
    date_action     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS parametres (
    id          SERIAL PRIMARY KEY,
    cle         VARCHAR(80) NOT NULL UNIQUE,
    valeur      TEXT NOT NULL,
    description TEXT
);

-- Index utiles pour la performance
CREATE INDEX IF NOT EXISTS idx_demandes_client ON demandes_demenagement(id_client);
CREATE INDEX IF NOT EXISTS idx_devis_demande ON devis(id_demande);
CREATE INDEX IF NOT EXISTS idx_reservations_demande ON reservations(id_demande);
CREATE INDEX IF NOT EXISTS idx_prestations_client ON prestations(id_client);
CREATE INDEX IF NOT EXISTS idx_positions_prestation_time ON positions_gps(id_prestation, horodatage DESC);
CREATE INDEX IF NOT EXISTS idx_paiements_reservation ON paiements(id_reservation);
