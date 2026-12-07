-- =====================================================================
-- SmartStock - preparation de MySQL 8
-- A executer une seule fois dans MySQL Workbench (connecte en root)
-- ou en ligne de commande :
--   mysql -u root -p < database/setup_mysql.sql
-- =====================================================================

CREATE DATABASE IF NOT EXISTS smartstock_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

-- Utilisateur dedie a l'application (evite d'utiliser root)
CREATE USER IF NOT EXISTS 'smartstock'@'localhost' IDENTIFIED BY 'smartstock';
GRANT ALL PRIVILEGES ON smartstock_db.* TO 'smartstock'@'localhost';
FLUSH PRIVILEGES;

-- Verification
SELECT 'Base smartstock_db et utilisateur smartstock crees.' AS resultat;

-- ---------------------------------------------------------------------
-- Le schema est cree et versionne par Flyway au demarrage de l'application
-- (src/main/resources/db/migration, V1 a V5).
-- Les donnees de demonstration (utilisateurs, categories, produits,
-- 30 ventes sur 30 jours) sont inserees par DataInitializer si la base
-- est vide. Aucune table n'est creee par Hibernate (ddl-auto=none).
--
-- Pour repartir d'une base vierge de demonstration :
--   DROP DATABASE IF EXISTS smartstock_db;
-- puis relancer ce script et l'application.
-- ---------------------------------------------------------------------
