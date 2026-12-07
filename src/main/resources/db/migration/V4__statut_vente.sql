-- =====================================================================
-- V4 : statut des ventes
-- =====================================================================
-- Une vente est PAYEE par defaut. Un retour integral la passe a
-- RETOURNEE, remet les quantites en stock et l'exclut du chiffre
-- d'affaires. Les ventes existantes restent evidemment PAYEE.
-- =====================================================================

ALTER TABLE sales ADD COLUMN statut VARCHAR(20) NOT NULL DEFAULT 'PAYEE';
