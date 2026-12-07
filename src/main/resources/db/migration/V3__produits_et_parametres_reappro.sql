-- =====================================================================
-- V3 : parametres de reapprovisionnement
-- =====================================================================
-- Chaque produit recoit son delai de livraison, sa couverture souhaitee
-- et son conditionnement de commande. Les valeurs par defaut permettent
-- aux produits existants de rester valides sans intervention manuelle.
--
-- La table app_settings stocke les parametres globaux du moteur
-- (fenetre d'analyse, coefficient z, valeurs par defaut des formulaires).
-- =====================================================================

ALTER TABLE products ADD COLUMN lead_time_days INT NOT NULL DEFAULT 3;
ALTER TABLE products ADD COLUMN coverage_days INT NOT NULL DEFAULT 14;
ALTER TABLE products ADD COLUMN pack_size INT NOT NULL DEFAULT 1;

CREATE TABLE IF NOT EXISTS app_settings (
    id                     BIGINT AUTO_INCREMENT PRIMARY KEY,
    analysis_days          INT          NOT NULL,
    service_level_z        DECIMAL(4,2) NOT NULL,
    default_lead_time_days INT          NOT NULL,
    default_coverage_days  INT          NOT NULL,
    updated_at             TIMESTAMP(6) NOT NULL
);

INSERT INTO app_settings (id, analysis_days, service_level_z, default_lead_time_days,
                          default_coverage_days, updated_at)
VALUES (1, 30, 1.65, 3, 14, CURRENT_TIMESTAMP);
