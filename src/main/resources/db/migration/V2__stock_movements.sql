-- =====================================================================
-- V2 : journal des mouvements de stock
-- =====================================================================
-- Chaque ligne explique une variation de stock : type, quantite,
-- stock avant / apres, date, motif, utilisateur et vente eventuelle.
-- Les cles etrangeres garantissent qu'un mouvement pointe toujours vers
-- un produit, un utilisateur et une vente existants.
-- =====================================================================

CREATE TABLE IF NOT EXISTS stock_movements (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    produit_id     BIGINT       NOT NULL,
    type           VARCHAR(20)  NOT NULL,
    quantite       INT          NOT NULL,
    quantite_avant INT          NOT NULL,
    quantite_apres INT          NOT NULL,
    date           TIMESTAMP(6) NOT NULL,
    motif          VARCHAR(255),
    utilisateur_id BIGINT,
    vente_id       BIGINT,
    CONSTRAINT fk_movements_produit FOREIGN KEY (produit_id) REFERENCES products (id),
    CONSTRAINT fk_movements_utilisateur FOREIGN KEY (utilisateur_id) REFERENCES users (id),
    CONSTRAINT fk_movements_vente FOREIGN KEY (vente_id) REFERENCES sales (id)
);

CREATE INDEX idx_movements_produit ON stock_movements (produit_id);
CREATE INDEX idx_movements_date ON stock_movements (date);
