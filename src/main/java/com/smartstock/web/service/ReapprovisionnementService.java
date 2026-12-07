package com.smartstock.web.service;

import com.smartstock.entity.AppSettings;
import com.smartstock.entity.LigneVente;
import com.smartstock.entity.PrioriteReappro;
import com.smartstock.entity.Produit;
import com.smartstock.entity.StatutVente;
import com.smartstock.entity.Vente;
import com.smartstock.repository.ProduitRepository;
import com.smartstock.repository.VenteRepository;
import com.smartstock.web.dto.SuggestionReappro;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Moteur de reapprovisionnement intelligent (Smart Replenishment).
 *
 * <p>Ce n'est pas une intelligence artificielle : c'est un moteur de decision
 * deterministe, base sur l'historique reel des ventes et sur des formules de
 * gestion de stock classiques. Chaque recommandation peut etre recalculee a
 * la main par un etudiant, ce qui la rend verifiable devant un jury.</p>
 *
 * <h2>Formules utilisees</h2>
 * <ol>
 *   <li><b>Consommation moyenne journaliere</b> : CMJ = quantite vendue / nombre de jours.</li>
 *   <li><b>Ecart-type</b> {@code sigma} : ecart-type (echantillon) des ventes journalieres,
 *       jours sans vente inclus (valeur 0), ce qui evite de sous-estimer la variabilite.</li>
 *   <li><b>Stock de securite</b> : SS = z x sigma x racine(LT), ou LT est le delai de livraison
 *       en jours et z le coefficient du niveau de service (1,65 pour 95 %).</li>
 *   <li><b>Point de commande</b> : ROP = CMJ x LT + SS.</li>
 *   <li><b>Cible</b> : CMJ x (LT + couverture) + SS, puis quantite = cible - stock,
 *       jamais negative, arrondie au conditionnement superieur.</li>
 * </ol>
 *
 * <p><b>Limites assumees</b> : la demande est supposee stationnaire sur la periode,
 * la formule SS suppose une demande normalement distribuee et un delai fixe,
 * et les ventes perdues (ruptures) ne sont pas observees. Ces hypotheses sont
 * documentees dans {@code docs/CHALLENGE-JAVA-2026.md}.</p>
 */
@Service
@Transactional(readOnly = true)
public class ReapprovisionnementService {

    private final ProduitRepository produits;
    private final VenteRepository ventes;
    private final AppSettingsService settingsService;

    public ReapprovisionnementService(ProduitRepository produits, VenteRepository ventes,
                                      AppSettingsService settingsService) {
        this.produits = produits;
        this.ventes = ventes;
        this.settingsService = settingsService;
    }

    /** Toutes les recommandations, triees de la plus urgente a la moins urgente. */
    public List<SuggestionReappro> suggestions() {
        return suggestions(null, null);
    }

    /**
     * Recommandations filtrees.
     *
     * @param priorite    priorite exacte (null = toutes)
     * @param categorieId categorie du produit (null = toutes)
     */
    public List<SuggestionReappro> suggestions(PrioriteReappro priorite, Long categorieId) {
        AppSettings parametres = settingsService.parametres();
        int jours = Math.max(1, parametres.getAnalysisDays());
        double z = parametres.getServiceLevelZ() == null ? 1.65
                : parametres.getServiceLevelZ().doubleValue();

        Map<Long, int[]> ventesParJour = ventesParJour(jours);
        List<SuggestionReappro> resultat = new ArrayList<>();
        for (Produit produit : produits.findAllTriesParNom()) {
            if (categorieId != null && !categorieId.equals(produit.getCategorie().getId())) {
                continue;
            }
            SuggestionReappro suggestion = calculer(produit,
                    ventesParJour.getOrDefault(produit.getId(), new int[jours]), jours, z);
            if (priorite == null || suggestion.priorite() == priorite) {
                resultat.add(suggestion);
            }
        }
        resultat.sort(Comparator
                .comparingInt((SuggestionReappro s) -> s.priorite().getRang()).reversed()
                .thenComparing(s -> s.couvertureJours() == null ? Double.MAX_VALUE : s.couvertureJours())
                .thenComparing(s -> s.produit().getNom()));
        return resultat;
    }

    /**
     * Regroupe les quantites vendues par produit et par jour sur la fenetre d'analyse.
     * Les ventes retournees sont exclues : elles ne representent pas une consommation reelle.
     */
    private Map<Long, int[]> ventesParJour(int jours) {
        LocalDate debut = LocalDate.now().minusDays(jours - 1L);
        LocalDateTime debutHeure = debut.atStartOfDay();
        Map<Long, int[]> matrice = new HashMap<>();

        for (Vente vente : ventes.findByDateGreaterThanEqualOrderByDateAsc(debutHeure)) {
            if (vente.getStatut() != StatutVente.PAYEE) {
                continue;
            }
            int offset = (int) ChronoUnit.DAYS.between(debut, vente.getDate().toLocalDate());
            if (offset < 0 || offset >= jours) {
                continue;
            }
            for (LigneVente ligne : vente.getLignes()) {
                matrice.computeIfAbsent(ligne.getProduit().getId(), cle -> new int[jours])[offset]
                        += ligne.getQuantite();
            }
        }
        return matrice;
    }

    /**
     * Calcul complet d'une recommandation. Methode publique pour etre testee
     * directement avec un historique fabrique a la main.
     *
     * @param produit      produit analyse
     * @param ventes       tableau des quantites vendues par jour (taille = periode)
     * @param jours        longueur de la periode d'analyse
     * @param z            coefficient de niveau de service
     */
    public SuggestionReappro calculer(Produit produit, int[] ventes, int jours, double z) {
        int periode = Math.max(1, jours);
        int[] historique = ventes != null ? ventes : new int[periode];

        double total = 0;
        for (int v : historique) {
            total += v;
        }
        double cmj = total / periode;

        // Ecart-type d'echantillon (n-1) : plus prudent qu'un ecart-type de population.
        double variance = 0;
        if (periode > 1 && cmj > 0) {
            for (int v : historique) {
                double ecart = v - cmj;
                variance += ecart * ecart;
            }
            variance /= (periode - 1);
        }
        double sigma = Math.sqrt(variance);

        int delai = Math.max(1, produit.getLeadTimeDays());
        int couverture = Math.max(1, produit.getCoverageDays());
        int pack = Math.max(1, produit.getPackSize());
        int stock = Math.max(0, produit.getQuantiteStock());

        int stockSecurite = (int) Math.ceil(z * sigma * Math.sqrt(delai));
        int pointCommande = (int) Math.ceil(cmj * delai + stockSecurite);
        double cible = cmj * (delai + couverture) + stockSecurite;

        int manque = (int) Math.ceil(cible - stock);
        int quantite = manque <= 0 ? 0 : arrondirAuConditionnement(manque, pack);

        Double couvertureJours = cmj > 0 ? arrondir1(stock / cmj) : null;
        PrioriteReappro priorite = priorite(produit, stock, pointCommande, couvertureJours, delai, couverture);

        BigDecimal valeur = produit.getPrixUnitaire()
                .multiply(BigDecimal.valueOf(quantite))
                .setScale(2, RoundingMode.HALF_UP);

        String explication = expliquer(produit, stock, cmj, sigma, total, periode, delai,
                couverture, stockSecurite, pointCommande, quantite, pack, couvertureJours);

        return new SuggestionReappro(produit, stock, arrondir2(cmj), arrondir2(sigma),
                stockSecurite, pointCommande, couvertureJours, quantite, priorite, explication, valeur);
    }

    /**
     * Regles de priorite, volontairement explicites et testables :
     * <ul>
     *   <li>CRITICAL : stock a zero (rupture) ;</li>
     *   <li>HIGH : stock inferieur ou egal au point de commande ;</li>
     *   <li>MEDIUM : couverture inferieure au delai + une semaine ;</li>
     *   <li>LOW : sous le seuil d'alerte, ou couverture inferieure a la cible ;</li>
     *   <li>NORMAL : aucun besoin identifie.</li>
     * </ul>
     */
    public PrioriteReappro priorite(Produit produit, int stock, int pointCommande,
                                    Double couvertureJours, int delai, int couverture) {
        if (stock <= 0) {
            return PrioriteReappro.CRITICAL;
        }
        if (stock <= pointCommande) {
            return PrioriteReappro.HIGH;
        }
        if (couvertureJours != null && couvertureJours < delai + 7) {
            return PrioriteReappro.MEDIUM;
        }
        if (produit.isEnAlerte() || (couvertureJours != null && couvertureJours < delai + couverture)) {
            return PrioriteReappro.LOW;
        }
        return PrioriteReappro.NORMAL;
    }

    /** Arrondit une quantite au multiple de conditionnement directement superieur. */
    public int arrondirAuConditionnement(int quantite, int pack) {
        int conditionnement = Math.max(1, pack);
        if (quantite <= 0) {
            return 0;
        }
        return ((quantite + conditionnement - 1) / conditionnement) * conditionnement;
    }

    private String expliquer(Produit produit, int stock, double cmj, double sigma,
                             double total, int periode, int delai, int couverture,
                             int stockSecurite, int pointCommande, int quantite,
                             int pack, Double couvertureJours) {
        String base = String.format(Locale.FRENCH,
                "%d u vendues sur %d j, soit %.1f u/j (ecart-type %.1f). "
                        + "Delai %d j, couverture visée %d j : securite %d u, point de commande %d u. ",
                (int) total, periode, cmj, sigma, delai, couverture, stockSecurite, pointCommande);
        String situation = couvertureJours == null
                ? "Aucune vente sur la periode : pas de consommation a couvrir. "
                : String.format(Locale.FRENCH, "Stock %d u, soit environ %.1f j de couverture. ", stock, couvertureJours);
        String decision;
        if (quantite <= 0) {
            decision = "Aucune commande necessaire : le stock couvre deja la cible.";
        } else {
            decision = String.format(Locale.FRENCH,
                    "Commander %d u (%d pack(s) de %d) pour reconstituer la cible %.0f u.",
                    quantite, (int) Math.ceil((double) quantite / pack), pack,
                    cmj * (delai + couverture) + stockSecurite);
        }
        return base + situation + decision;
    }

    private double arrondir1(double valeur) {
        return Math.round(valeur * 10.0) / 10.0;
    }

    private double arrondir2(double valeur) {
        return Math.round(valeur * 100.0) / 100.0;
    }
}
