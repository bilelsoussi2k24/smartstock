package com.smartstock.service;

import com.smartstock.exception.DonneeInvalideException;
import com.smartstock.model.Categorie;
import com.smartstock.model.LigneVente;
import com.smartstock.model.TableauDeBord;
import com.smartstock.model.Vente;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Service de calcul des statistiques commerciales.
 *
 * <p>Il exploite l'API Stream de Java 17 pour agréger les ventes :
 * chiffre d'affaires, panier moyen, classement des produits, répartition
 * par catégorie.</p>
 *
 * <p>بالدارجة: هذي الكلاسة تحسب الأرقام: قداش ربحنا، قداش بعنا،
 * شنوّة المنتج اللي يتباع أكثر، وقداش كل صنف جاب. نستعملو streams
 * باش نكتبو الحساب في سطور قليلة.</p>
 */
public class StatistiqueService {

    private final VenteService venteService;
    private final ProduitService produitService;
    private final StockService stockService;

    public StatistiqueService(VenteService venteService, ProduitService produitService,
                              StockService stockService) {
        if (venteService == null || produitService == null || stockService == null) {
            throw new DonneeInvalideException("Les services de statistiques sont obligatoires.");
        }
        this.venteService = venteService;
        this.produitService = produitService;
        this.stockService = stockService;
    }

    public BigDecimal chiffreAffairesTotal() {
        return venteService.chiffreAffaires();
    }

    public int nombreVentes() {
        return venteService.nombreVentes();
    }

    public int quantiteTotaleVendue() {
        return venteService.quantiteTotaleVendue();
    }

    /**
     * @return chiffre d'affaires moyen par vente (0,00 si aucune vente)
     */
    public BigDecimal panierMoyen() {
        if (nombreVentes() == 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return chiffreAffairesTotal().divide(BigDecimal.valueOf(nombreVentes()), 2, RoundingMode.HALF_UP);
    }

    /**
     * Classe les produits par quantité vendue décroissante.
     *
     * @param limite nombre maximum de produits à renvoyer
     * @return map nom du produit → quantité vendue, dans l'ordre du classement
     */
    public Map<String, Integer> produitsLesPlusVendus(int limite) {
        Map<String, Integer> quantites = new LinkedHashMap<>();
        for (Vente vente : venteService.getHistorique()) {
            for (LigneVente ligne : vente.getLignes()) {
                quantites.merge(ligne.getProduit().getNom(), ligne.getQuantite(), Integer::sum);
            }
        }
        return quantites.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(Math.max(0, limite))
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (premier, second) -> premier,
                        LinkedHashMap::new));
    }

    /**
     * @return chiffre d'affaires par catégorie, catégories triées par nom
     */
    public Map<Categorie, BigDecimal> chiffreAffairesParCategorie() {
        Map<Categorie, BigDecimal> resultat = new TreeMap<>(Comparator.comparing(Enum::name));
        for (Vente vente : venteService.getHistorique()) {
            for (LigneVente ligne : vente.getLignes()) {
                resultat.merge(ligne.getProduit().getCategorie(), ligne.getTotal(), BigDecimal::add);
            }
        }
        return resultat;
    }

    /**
     * Construit le tableau de bord complet en une seule opération.
     */
    public TableauDeBord tableauDeBord() {
        return new TableauDeBord(
                nombreProduits(),
                nombreVentes(),
                chiffreAffairesTotal(),
                panierMoyen(),
                valeurStock(),
                quantiteTotaleVendue(),
                stockService.produitsEnRupture(),
                stockService.produitsStockFaible(),
                produitsLesPlusVendus(5));
    }

    public BigDecimal valeurStock() {
        return stockService.valeurTotaleStock();
    }

    public int nombreProduitsEnAlerte() {
        return stockService.produitsEnAlerte().size();
    }

    public int nombreProduits() {
        return produitService.nombreProduits();
    }
}
