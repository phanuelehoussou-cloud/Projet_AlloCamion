# Base de données PostgreSQL — Projet AlloCamion

Ce dossier contient les scripts SQL complets des **18 tables** correspondant aux classes `com.allocamion.model`.

## Contenu

- `01_create_database.sql` : Création de la base `allocamion` (UTF-8).
- `02_schema_allocamion.sql` : Création des 18 tables, clés primaires/étrangères (`ON DELETE RESTRICT` par défaut, `ON DELETE CASCADE` sur `detail_devis`), contraintes `CHECK` alignées sur les enums Java, et index (FK, recherche client, détection de conflits RG06/RG07).
- `03_seed_referentiel.sql` : Insertion idempotente des 4 rôles (`ADMINISTRATEUR`, `AGENT_GESTION`, `RESPONSABLE_LOGISTIQUE`, `AGENT_FINANCIER`) et paramètres initiaux.

## Exécution dans PostgreSQL 17 (Windows)

### 1. Si vous avez oublié le mot de passe `postgres`
Ouvrez **pgAdmin 4** (ou utilisez le terminal Windows en administrateur si vous devez réinitialiser le mot de passe selon la procédure PostgreSQL officielle) :
- Une fois connecté avec votre compte PostgreSQL, ou via `psql` :

```powershell
psql -U postgres -f database/01_create_database.sql
psql -U postgres -d allocamion -f database/02_schema_allocamion.sql
psql -U postgres -d allocamion -f database/03_seed_referentiel.sql
```

### 2. Vérifier les 18 tables créées

```powershell
psql -U postgres -d allocamion -c "\dt"
```

## Pousser cette branche sur GitHub (quand vous êtes prêt)

```powershell
cd C:\Users\PC\Desktop\Projet_AlloCamion
git push -u origin feature/bdd-postgres
```
