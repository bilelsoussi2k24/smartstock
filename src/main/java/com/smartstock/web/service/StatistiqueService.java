package com.smartstock.web.service;

import com.smartstock.entity.LigneVente;
import com.smartstock.entity.StatutVente;
import com.smartstock.entity.Vente;
import com.smartstock.repository.VenteRepository;
import com.smartstock.web.dto.PointJour;
import com.smartstock.web.dto.ProduitVendu;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Calculs statistiques a partir des vraies ventes de la base. */
@Service
@Transactional(readOnly = true)
public class StatistiqueService {

    private final VenteRepository ventes;
    private final ProduitService produitService;

    public StatistiqueService(VenteRepository ventes, ProduitService produitService) {
        this.ventes = ventes;
        this.produitService = produitService;
    }

    /** Les ventes retournees ne sont pas du chiffre d'affaires. */
    private boolean estPayee(Vente vente) {
        return vente.getStatut() == StatutVente.PAYEE;
    }

    public BigDecimal chiffreAffaires() {
        return ventes.findAll().stream()
                .filter(this::estPayee)
                .map(Vente::getTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public long nombreVentes() {
        return ventes.findAll().stream().filter(this::estPayee).count();
    }

    public long quantiteVendue() {
        return ventes.findAll().stream()
                .filter(this::estPayee)
                .flatMap(v -> v.getLignes().stream())
                .mapToLong(LigneVente::getQuantite)
                .sum();
    }

    public BigDecimal panierMoyen() {
        long nombre = nombreVentes();
        if (nombre == 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return chiffreAffaires().divide(BigDecimal.valueOf(nombre), 2, RoundingMode.HALF_UP);
    }

    public BigDecimal valeurStock() {
        return produitService.valeurStock();
    }

    /** Chiffre d'affaires des {@code jours} derniers jours, jours vides inclus. */
    public List<PointJour> chiffreAffairesParJour(int jours) {
        LocalDate debut = LocalDate.now().minusDays(jours - 1L);
        Map<LocalDate, BigDecimal> parJour = new TreeMap<>();
        for (int i = 0; i < jours; i++) {
            parJour.put(debut.plusDays(i), BigDecimal.ZERO);
        }
        ventes.findAll().stream()
                .filter(this::estPayee)
                .filter(v -> !v.getDate().toLocalDate().isBefore(debut))
                .forEach(v -> parJour.merge(v.getDate().toLocalDate(), v.getTotal(), BigDecimal::add));

        List<PointJour> points = new ArrayList<>();
        parJour.forEach((jour, montant) -> points.add(new PointJour(jour, montant.setScale(2, RoundingMode.HALF_UP))));
        return points;
    }

    /** Classement des produits par quantite vendue. */
    public List<ProduitVendu> produitsLesPlusVendus(int limite) {
        Map<String, long[]> quantites = new LinkedHashMap<>();
        Map<String, BigDecimal> ca = new LinkedHashMap<>();
        for (Vente vente : ventes.findAll()) {
            if (!estPayee(vente)) {
                continue;
            }
            for (LigneVente ligne : vente.getLignes()) {
                String nom = ligne.getProduit().getNom();
                quantites.computeIfAbsent(nom, k -> new long[1])[0] += ligne.getQuantite();
                ca.merge(nom, ligne.getTotal(), BigDecimal::add);
            }
        }
        return quantites.entrySet().stream()
                .map(e -> new ProduitVendu(e.getKey(), e.getValue()[0], ca.get(e.getKey())))
                .sorted(Comparator.comparingLong(ProduitVendu::quantite).reversed()
                        .thenComparing(ProduitVendu::nom))
                .limit(Math.max(0, limite))
                .toList();
    }

    /** Chiffre d'affaires par categorie de produit. */
    public Map<String, BigDecimal> chiffreAffairesParCategorie() {
        Map<String, BigDecimal> resultat = new TreeMap<>();
        for (Vente vente : ventes.findAll()) {
            if (!estPayee(vente)) {
                continue;
            }
            for (LigneVente ligne : vente.getLignes()) {
                resultat.merge(ligne.getProduit().getCategorie().getNom(), ligne.getTotal(), BigDecimal::add);
            }
        }
        return resultat;
    }
}
