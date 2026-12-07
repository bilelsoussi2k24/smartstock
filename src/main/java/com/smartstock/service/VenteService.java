package com.smartstock.service;

import com.smartstock.exception.DonneeInvalideException;
import com.smartstock.exception.StockInsuffisantException;
import com.smartstock.model.LigneVente;
import com.smartstock.model.Produit;
import com.smartstock.model.Vente;
import com.smartstock.util.ValidationUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Service de gestion des ventes.
 *
 * <p>Une vente est « tout ou rien » : toutes les lignes sont d'abord
 * vérifiées (produit existant, quantité positive, stock suffisant), puis le
 * stock est décrémenté et la vente est enregistrée. Si une seule ligne est
 * invalide, aucune quantité n'est modifiée.</p>
 *
 * <p>بالدارجة: كي نعملو بيع متعدد، نتأكدو الأول من كل السطور.
 * كان حتى سطر فيه مشكل (كمية كبيرة ولا منتج ما موجودش)، ما نبدلوش
 * حتى كمية في المخزون: يا الكل يا لا شيء.</p>
 */
public class VenteService {

    private final ProduitService produitService;
    private final StockService stockService;
    private final List<Vente> ventes = new ArrayList<>();
    private int prochainId = 1;

    public VenteService(ProduitService produitService, StockService stockService) {
        if (produitService == null || stockService == null) {
            throw new DonneeInvalideException("Les services produit et stock sont obligatoires.");
        }
        this.produitService = produitService;
        this.stockService = stockService;
    }

    /**
     * Effectue une vente d'un seul produit.
     */
    public Vente effectuerVente(int produitId, int quantite) {
        Map<Integer, Integer> panier = new LinkedHashMap<>();
        panier.put(produitId, quantite);
        return effectuerVente(panier);
    }

    /**
     * Effectue une vente contenant plusieurs produits.
     *
     * @param quantitesParProduit identifiant du produit associé à la quantité vendue
     * @return la vente enregistrée
     * @throws DonneeInvalideException  si le panier est vide ou contient une quantité invalide
     * @throws com.smartstock.exception.ProduitIntrouvableException si un produit n'existe pas
     * @throws StockInsuffisantException si le stock d'un produit est insuffisant
     */
    public Vente effectuerVente(Map<Integer, Integer> quantitesParProduit) {
        if (quantitesParProduit == null || quantitesParProduit.isEmpty()) {
            throw new DonneeInvalideException("Une vente doit contenir au moins un produit.");
        }

        // Étape 1 : tout vérifier avant de modifier quoi que ce soit.
        Map<Produit, Integer> panier = new LinkedHashMap<>();
        for (Map.Entry<Integer, Integer> entree : quantitesParProduit.entrySet()) {
            Integer produitId = entree.getKey();
            if (produitId == null) {
                throw new DonneeInvalideException("L'identifiant du produit est obligatoire.");
            }
            int quantite = entree.getValue() == null ? 0 : entree.getValue();
            ValidationUtil.validerQuantitePositive(quantite, "quantité vendue");

            Produit produit = produitService.rechercherParId(produitId);
            if (produit.getQuantiteStock() < quantite) {
                throw new StockInsuffisantException(produit.getNom(), produit.getQuantiteStock(), quantite);
            }
            panier.put(produit, quantite);
        }

        // Étape 2 : décrémenter le stock et construire la vente.
        Vente vente = new Vente(prochainId++, LocalDateTime.now());
        for (Map.Entry<Produit, Integer> entree : panier.entrySet()) {
            Produit produit = entree.getKey();
            int quantite = entree.getValue();
            stockService.sortieStock(produit.getId(), quantite);
            vente.ajouterLigne(new LigneVente(produit, quantite, produit.getPrixUnitaire()));
        }

        ventes.add(vente);
        return vente;
    }

    /**
     * Réinsère une vente chargée depuis une sauvegarde, en conservant son
     * identifiant et sa date. Le stock n'est pas modifié : il a déjà été
     * sauvegardé dans son état courant.
     *
     * @throws DonneeInvalideException si la vente est nulle, vide ou déjà connue
     */
    public void restaurerVente(Vente vente) {
        if (vente == null) {
            throw new DonneeInvalideException("La vente à restaurer est obligatoire.");
        }
        if (vente.getLignes().isEmpty()) {
            throw new DonneeInvalideException("Une vente restaurée doit contenir au moins une ligne.");
        }
        if (ventes.stream().anyMatch(existante -> existante.getId() == vente.getId())) {
            throw new DonneeInvalideException("Une vente avec l'identifiant " + vente.getId() + " existe déjà.");
        }
        ventes.add(vente);
        prochainId = Math.max(prochainId, vente.getId() + 1);
    }

    /**
     * @return l'historique des ventes, de la plus récente à la plus ancienne
     */
    public List<Vente> getHistorique() {
        return ventes.stream()
                .sorted(Comparator.comparing(Vente::getDate).reversed()
                        .thenComparing(Vente::getId, Comparator.reverseOrder()))
                .toList();
    }

    /**
     * @return chiffre d'affaires cumulé de toutes les ventes
     */
    public BigDecimal chiffreAffaires() {
        return ventes.stream()
                .map(Vente::getTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public int nombreVentes() {
        return ventes.size();
    }

    /**
     * @return nombre total d'unités vendues, toutes ventes confondues
     */
    public int quantiteTotaleVendue() {
        return ventes.stream().mapToInt(Vente::getQuantiteTotale).sum();
    }
}
