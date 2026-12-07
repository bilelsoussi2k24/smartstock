package com.smartstock.service;

import com.smartstock.exception.DonneeInvalideException;
import com.smartstock.exception.StockInsuffisantException;
import com.smartstock.model.Produit;
import com.smartstock.util.ValidationUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;

/**
 * Service responsable des mouvements de stock : entrées, sorties,
 * quantités disponibles et alertes de stock faible.
 *
 * <p>Ce service ne stocke pas les produits lui-même : il s'appuie sur
 * {@link ProduitService} (injection de dépendance par le constructeur).
 * Toutes les modifications de quantité passent par ici.</p>
 *
 * <p>بالدارجة: هذي الكلاسة تتكلف بالكميات: كي يدخل بضاعة جديدة،
 * كي نبيعو، وكي نلوّجو على المنتجات اللي قربت تخلص.
 * ما تحفظش المنتجات وحدها، تطلبهم من ProduitService.</p>
 */
public class StockService {

    private final ProduitService produitService;

    public StockService(ProduitService produitService) {
        if (produitService == null) {
            throw new DonneeInvalideException("Le service produit est obligatoire.");
        }
        this.produitService = produitService;
    }

    /**
     * Ajoute une quantité au stock d'un produit.
     *
     * @throws DonneeInvalideException     si la quantité n'est pas strictement positive
     * @throws com.smartstock.exception.ProduitIntrouvableException si le produit n'existe pas
     */
    public void entreeStock(int produitId, int quantite) {
        int quantiteValide = ValidationUtil.validerQuantitePositive(quantite, "quantité d'entrée");
        Produit produit = produitService.rechercherParId(produitId);
        produit.setQuantiteStock(produit.getQuantiteStock() + quantiteValide);
    }

    /**
     * Retire une quantité du stock d'un produit.
     *
     * @throws StockInsuffisantException si la quantité demandée dépasse le stock
     */
    public void sortieStock(int produitId, int quantite) {
        int quantiteValide = ValidationUtil.validerQuantitePositive(quantite, "quantité de sortie");
        Produit produit = produitService.rechercherParId(produitId);
        if (produit.getQuantiteStock() < quantiteValide) {
            throw new StockInsuffisantException(produit.getNom(), produit.getQuantiteStock(), quantiteValide);
        }
        produit.setQuantiteStock(produit.getQuantiteStock() - quantiteValide);
    }

    /**
     * Fixe directement la quantité en stock (inventaire, correction).
     */
    public void definirQuantite(int produitId, int quantite) {
        Produit produit = produitService.rechercherParId(produitId);
        produit.setQuantiteStock(ValidationUtil.validerQuantite(quantite, "quantité en stock"));
    }

    public int quantiteDisponible(int produitId) {
        return produitService.rechercherParId(produitId).getQuantiteStock();
    }

    /**
     * @return les produits en alerte, du stock le plus faible au plus élevé
     */
    public List<Produit> produitsEnAlerte() {
        return produitService.listerProduits().stream()
                .filter(Produit::estEnAlerte)
                .sorted(Comparator.comparingInt(Produit::getQuantiteStock))
                .toList();
    }

    /**
     * @return les produits dont le stock est exactement à zéro
     */
    public List<Produit> produitsEnRupture() {
        return produitService.listerProduits().stream()
                .filter(produit -> produit.getQuantiteStock() == 0)
                .toList();
    }

    /**
     * @return les produits dont le stock est bas mais pas encore nul,
     *         du stock le plus faible au plus élevé
     */
    public List<Produit> produitsStockFaible() {
        return produitService.listerProduits().stream()
                .filter(produit -> produit.getQuantiteStock() > 0 && produit.estEnAlerte())
                .sorted(Comparator.comparingInt(Produit::getQuantiteStock))
                .toList();
    }

    /**
     * @return valeur financière totale du stock de tous les produits
     */
    public BigDecimal valeurTotaleStock() {
        return produitService.listerProduits().stream()
                .map(Produit::valeurStock)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }
}
