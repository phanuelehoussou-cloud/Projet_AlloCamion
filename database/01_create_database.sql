-- ============================================================================
-- Script 01 : Création de la base de données PostgreSQL pour AlloCamion
-- Exécuter connecté en tant que superutilisateur (ex: postgres) sur la base 'postgres'
-- ============================================================================

CREATE DATABASE allocamion
    WITH
    OWNER = postgres
    ENCODING = 'UTF8'
    TEMPLATE = template0;
