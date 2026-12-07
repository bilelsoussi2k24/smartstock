package com.smartstock.web.service;

import com.smartstock.entity.LigneVente;
import com.smartstock.entity.Produit;
import com.smartstock.entity.StatutVente;
import com.smartstock.entity.Vente;
import com.smartstock.repository.VenteRepository;
import com.smartstock.web.dto.ProduitVendu;
import com.smartstock.web.dto.SuggestionReappro;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Facade de lecture utilisee par l'assistant IA.
 *
 * <p>Elle ne contient aucune formule inventee : elle interroge les services
 * metier existants ({@link ProduitService}, {@link StatistiqueService},
 * {@link ReapprovisionnementService}) et le repository des ventes pour les
 * periodes bornees. Toutes les methodes sont en lecture seule.</p>
 */
@Service
@Transactional(readOnly = true)
public class StockContextService {

    private final ProduitService produitService;
    private final StatistiqueService statistiqueService;
    private final ReapprovisionnementService reapprovisionnementService;
    private final VenteRepository ventes;

    public StockContextService(ProduitService produitService,
                               StatistiqueService statistiqueService,
                               ReapprovisionnementService reapprovisionnementService,
                               VenteRepository ventes) {
        this.produitService = produitService;
        this.statistiqueService = statistiqueService;
        this.reapprovisionnementService = reapprovisionnementService;
        this.ventes = ventes;
    }

    public long nombreProduits() {
        return produitService.compter();
    }

    public BigDecimal valeurStock() {
        return produitService.valeurStock();
    }

    public List<Produit> produits() {
        return produitService.lister();
    }

    public List<Produit> ruptures() {
        return produitService.enRupture();
    }

    public List<Produit> sousSeuil() {
        return produitService.stockFaible();
    }

    public List<ProduitVendu> topVendus(int limite) {
        return statistiqueService.produitsLesPlusVendus(limite);
    }

    public Map<String, BigDecimal> chiffreAffairesParCategorie() {
        return statistiqueService.chiffreAffairesParCategorie();
    }

    public List<SuggestionReappro> suggestions() {
        return reapprovisionnementService.suggestions();
    }

    /** Repartition du catalogue par categorie : nombre de produits et valeur. */
    public List<LigneCategorie> parCategorie() {
        Map<String, List<Produit>> groupes = produitService.lister().stream()
                .collect(Collectors.groupingBy(p -> p.getCategorie().getNom(),
                        TreeMap::new, Collectors.toList()));
        List<LigneCategorie> lignes = new ArrayList<>();
        groupes.forEach((nom, liste) -> {
            BigDecimal valeur = liste.stream()
                    .map(Produit::getValeurStock)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(2, RoundingMode.HALF_UP);
            lignes.add(new LigneCategorie(nom, liste.size(), valeur));
        });
        return lignes;
    }

    /** Ventes payees depuis une date (incluse). */
    public List<Vente> ventesPayeesDepuis(LocalDate debut) {
        return ventes.findByDateGreaterThanEqualOrderByDateAsc(debut.atStartOfDay()).stream()
                .filter(v -> v.getStatut() == StatutVente.PAYEE)
                .toList();
    }

    public long nombreVentesDepuis(LocalDate debut) {
        return ventesPayeesDepuis(debut).size();
    }

    public long articlesVendusDepuis(LocalDate debut) {
        return ventesPayeesDepuis(debut).stream()
                .flatMap(v -> v.getLignes().stream())
                .mapToLong(LigneVente::getQuantite)
                .sum();
    }

    public BigDecimal chiffreAffairesDepuis(LocalDate debut) {
        return ventesPayeesDepuis(debut).stream()
                .map(Vente::getTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    /** Quantite vendue par identifiant produit sur les N derniers jours. */
    public Map<Long, Integer> quantitesVendues(int jours) {
        LocalDate debut = LocalDate.now().minusDays(Math.max(1, jours) - 1L);
        Map<Long, Integer> quantites = new HashMap<>();
        for (Vente vente : ventesPayeesDepuis(debut)) {
            for (LigneVente ligne : vente.getLignes()) {
                quantites.merge(ligne.getProduit().getId(), ligne.getQuantite(), Integer::sum);
            }
        }
        return quantites;
    }

    /**
     * Produits encore en stock mais peu ou pas vendus sur la periode :
     * candidats a une promotion ou a une reduction de commande.
     */
    public List<Produit> rotationFaible(int jours, int ventesMax) {
        Map<Long, Integer> quantites = quantitesVendues(jours);
        return produitService.lister().stream()
                .filter(p -> p.getQuantiteStock() > 0)
                .filter(p -> quantites.getOrDefault(p.getId(), 0) <= ventesMax)
                .sorted(Comparator
                        .comparingInt((Produit p) -> quantites.getOrDefault(p.getId(), 0))
                        .thenComparing(Produit::getValeurStock, Comparator.reverseOrder()))
                .toList();
    }

    /** Ligne agregee par categorie. */
    public record LigneCategorie(String nom, long produits, BigDecimal valeur) {
    }
}
