-- =====================================================================
-- V5 : reprise du stock existant dans le journal
-- =====================================================================
-- Les produits crees avant l'arrivee du journal n'ont aucun mouvement.
-- On inscrit donc un mouvement STOCK_INITIAL pour chacun, ce qui rend le
-- journal coherent des la premiere consultation : stock courant = 0 +
-- mouvements enregistres. Le NOT EXISTS evite tout doublon (idempotence).
-- =====================================================================

INSERT INTO stock_movements (produit_id, type, quantite, quantite_avant, quantite_apres, date, motif)
SELECT p.id,
       'STOCK_INITIAL',
       p.quantite_stock,
       0,
       p.quantite_stock,
       CURRENT_TIMESTAMP,
       'Reprise du stock existant lors de la migration Flyway'
FROM products p
WHERE p.quantite_stock > 0
  AND NOT EXISTS (SELECT 1 FROM stock_movements m WHERE m.produit_id = p.id);
