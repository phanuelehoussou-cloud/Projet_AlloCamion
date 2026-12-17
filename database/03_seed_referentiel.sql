-- ============================================================================
-- Script 03 : Données initiales de référentiel (Rôles & Paramètres)
-- À exécuter connecté sur la base : allocamion
-- ============================================================================

BEGIN;

INSERT INTO role (nom, description) VALUES
    ('ADMINISTRATEUR',         'Gestion globale de l''application, utilisateurs et paramètres'),
    ('AGENT_GESTION',          'Clients, demandes, devis, réservations et dossiers'),
    ('RESPONSABLE_LOGISTIQUE', 'Véhicules, transporteurs, manutentionnaires et interventions'),
    ('AGENT_FINANCIER',        'Paiements, dépenses, soldes et rapports financiers')
ON CONFLICT (nom) DO NOTHING;

INSERT INTO parametre (cle, valeur, description) VALUES
    ('NOM_ENTREPRISE',  'AlloCamion', 'Nom affiché sur les documents et devis'),
    ('DEVISE',          'FCFA',       'Devise utilisée pour les devis, paiements et dépenses'),
    ('VALIDITE_DEVIS',  '30',         'Durée de validité par défaut d''un devis (en jours)')
ON CONFLICT (cle) DO NOTHING;

COMMIT;
