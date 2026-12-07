-- =====================================================================
-- V1 : schema initial de SmartStock 360
-- =====================================================================
-- Ce script decrit la structure qui existait deja (creee par Hibernate
-- avant l'arrivee de Flyway). Il est ecrit en SQL portable pour pouvoir
-- tourner aussi bien sur MySQL 8 que sur H2 (utilise par les tests).
--
-- Sur une base existante, Flyway est baseline a la version 1 : ce script
-- n'est PAS rejoue, les donnees sont conservees. Sur une base vierge, il
-- cree toutes les tables.
-- =====================================================================

CREATE TABLE IF NOT EXISTS users (
    id        BIGINT AUTO_INCREMENT PRIMARY KEY,
    username  VARCHAR(50)  NOT NULL,
    password  VARCHAR(100) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    role      VARCHAR(20)  NOT NULL,
    enabled   BOOLEAN      NOT NULL,
    CONSTRAINT uk_users_username UNIQUE (username)
);

CREATE TABLE IF NOT EXISTS categories (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    nom         VARCHAR(80) NOT NULL,
    description VARCHAR(255),
    CONSTRAINT uk_categories_nom UNIQUE (nom)
);

CREATE TABLE IF NOT EXISTS products (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    nom            VARCHAR(120)  NOT NULL,
    categorie_id   BIGINT        NOT NULL,
    prix_unitaire  DECIMAL(10,2) NOT NULL,
    quantite_stock INT           NOT NULL,
    seuil_alerte   INT           NOT NULL,
    created_at     TIMESTAMP(6)  NOT NULL,
    CONSTRAINT uk_products_nom UNIQUE (nom),
    CONSTRAINT fk_products_categorie FOREIGN KEY (categorie_id) REFERENCES categories (id)
);

CREATE TABLE IF NOT EXISTS sales (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    date       TIMESTAMP(6)  NOT NULL,
    vendeur_id BIGINT,
    total      DECIMAL(12,2) NOT NULL,
    CONSTRAINT fk_sales_vendeur FOREIGN KEY (vendeur_id) REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS sale_items (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    vente_id      BIGINT        NOT NULL,
    produit_id    BIGINT        NOT NULL,
    quantite      INT           NOT NULL,
    prix_unitaire DECIMAL(10,2) NOT NULL,
    CONSTRAINT fk_sale_items_vente FOREIGN KEY (vente_id) REFERENCES sales (id),
    CONSTRAINT fk_sale_items_produit FOREIGN KEY (produit_id) REFERENCES products (id)
);
