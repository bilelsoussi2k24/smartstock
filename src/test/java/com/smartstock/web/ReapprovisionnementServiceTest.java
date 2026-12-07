package com.smartstock.web;

import com.smartstock.entity.Categorie;
import com.smartstock.entity.PrioriteReappro;
import com.smartstock.entity.Produit;
import com.smartstock.repository.ProduitRepository;
import com.smartstock.repository.VenteRepository;
import com.smartstock.web.dto.SuggestionReappro;
import com.smartstock.web.service.AppSettingsService;
import com.smartstock.web.service.ReapprovisionnementService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Tests unitaires du moteur Smart Replenishment.
 *
 * <p>Le calcul est une fonction pure : on peut donc verifier les formules a la
 * main, sans base de donnees ni contexte Spring.</p>
 */
class ReapprovisionnementServiceTest {

    private ReapprovisionnementService service;
    private Categorie categorie;

    @BeforeEach
    void preparer() {
        service = new ReapprovisionnementService(
                mock(ProduitRepository.class), mock(VenteRepository.class), mock(AppSettingsService.class));
        categorie = new Categorie("Test", "Categorie de test");
    }

    private Produit produit(int stock, int seuil, int delai, int couverture, int pack) {
        Produit p = new Produit("Produit test", categorie, new BigDecimal("2.50"), stock, seuil);
        p.setLeadTimeDays(delai);
        p.setCoverageDays(couverture);
        p.setPackSize(pack);
        return p;
    }

    private int[] historique(int jours, int... valeurs) {
        int[] tableau = new int[jours];
        for (int i = 0; i < valeurs.length && i < jours; i++) {
            tableau[i] = valeurs[i];
        }
        return tableau;
    }

    @Test
    @DisplayName("CMJ = quantite vendue / nombre de jours, jours sans vente inclus")
    void consommationMoyenneJournaliere() {
        // 60 unites sur 30 jours = 2 unites par jour
        int[] ventes = new int[30];
        Arrays.fill(ventes, 2);
        SuggestionReappro s = service.calculer(produit(10, 2, 3, 14, 1), ventes, 30, 1.65);

        assertEquals(2.0, s.consommationMoyenne(), 0.001);
        assertEquals(0.0, s.ecartType(), 0.001, "Une demande constante a un ecart-type nul");
    }

    @Test
    @DisplayName("Ecart-type d'echantillon calcule sur les ventes journalieres")
    void ecartType() {
        // [0, 4, 0, 4] : moyenne 2, variance = 16/3, sigma = 2.309
        SuggestionReappro s = service.calculer(produit(10, 2, 3, 14, 1), historique(4, 0, 4, 0, 4), 4, 1.65);
        assertEquals(2.0, s.consommationMoyenne(), 0.001);
        assertEquals(2.309, s.ecartType(), 0.01);
    }

    @Test
    @DisplayName("Stock de securite = z x sigma x racine(delai)")
    void stockDeSecurite() {
        // sigma = 2.309, LT = 1, z = 1.65 -> 3.81 -> arrondi haut = 4
        SuggestionReappro s = service.calculer(produit(10, 2, 1, 14, 1), historique(4, 0, 4, 0, 4), 4, 1.65);
        assertEquals(4, s.stockSecurite());
    }

    @Test
    @DisplayName("Point de commande = CMJ x delai + stock de securite")
    void pointDeCommande() {
        int[] ventes = new int[30];
        Arrays.fill(ventes, 4); // CMJ = 4, sigma = 0
        SuggestionReappro s = service.calculer(produit(10, 2, 5, 10, 1), ventes, 30, 1.65);
        assertEquals(0, s.stockSecurite());
        assertEquals(20, s.pointCommande(), "4 u/j x 5 j + 0 = 20");
    }

    @Test
    @DisplayName("Quantite recommandee : cible - stock, arrondie au conditionnement")
    void quantiteRecommandeeArrondie() {
        int[] ventes = new int[30];
        Arrays.fill(ventes, 2); // CMJ = 2, sigma = 0
        // cible = 2 x (5 + 10) = 30 ; stock 3 -> manque 27 -> pack 4 -> 28
        SuggestionReappro s = service.calculer(produit(3, 2, 5, 10, 4), ventes, 30, 1.65);
        assertEquals(28, s.quantiteRecommandee());
        assertEquals(70.0, s.valeurEstimee().doubleValue(), 0.001, "28 x 2,50 = 70,00 DT");
    }

    @Test
    @DisplayName("Aucune recommandation negative : un stock suffisant ne commande rien")
    void pasDeRecommandationNegative() {
        int[] ventes = new int[30];
        Arrays.fill(ventes, 1);
        SuggestionReappro s = service.calculer(produit(500, 10, 3, 14, 6), ventes, 30, 1.65);
        assertEquals(0, s.quantiteRecommandee());
        assertTrue(s.getNombrePacks() == 0);
    }

    @Test
    @DisplayName("Produit sans historique : CMJ nulle, couverture inconnue, pas de commande")
    void produitSansHistorique() {
        SuggestionReappro s = service.calculer(produit(8, 3, 3, 14, 1), new int[30], 30, 1.65);
        assertEquals(0.0, s.consommationMoyenne(), 0.001);
        assertEquals(0, s.stockSecurite());
        assertEquals(0, s.pointCommande());
        assertNull(s.couvertureJours());
        assertEquals(0, s.quantiteRecommandee());
        assertEquals(PrioriteReappro.NORMAL, s.priorite());
    }

    @Test
    @DisplayName("Les cinq niveaux de priorite sont atteignables avec des regles explicites")
    void cinqNiveauxDePriorite() {
        int[] ventes = new int[30];
        Arrays.fill(ventes, 4); // CMJ = 4, sigma = 0 -> ROP = 4 x LT

        // Rupture : stock 0
        assertEquals(PrioriteReappro.CRITICAL,
                service.calculer(produit(0, 2, 5, 10, 1), ventes, 30, 1.65).priorite());
        // Eleve : stock 15 > 0 et <= ROP 20
        assertEquals(PrioriteReappro.HIGH,
                service.calculer(produit(15, 2, 5, 10, 1), ventes, 30, 1.65).priorite());
        // Moyen : couverture 7,5 j < 5 + 7
        assertEquals(PrioriteReappro.MEDIUM,
                service.calculer(produit(30, 2, 5, 10, 1), ventes, 30, 1.65).priorite());
        // Faible : couverture 13 j (>= 12 mais < 5 + 10)
        assertEquals(PrioriteReappro.LOW,
                service.calculer(produit(52, 2, 5, 10, 1), ventes, 30, 1.65).priorite());
        // Normal : couverture 25 j
        assertEquals(PrioriteReappro.NORMAL,
                service.calculer(produit(100, 2, 5, 10, 1), ventes, 30, 1.65).priorite());
    }

    @Test
    @DisplayName("Arrondi au conditionnement superieur")
    void arrondiConditionnement() {
        assertEquals(36, service.arrondirAuConditionnement(25, 12));
        assertEquals(24, service.arrondirAuConditionnement(24, 12));
        assertEquals(0, service.arrondirAuConditionnement(0, 12));
        assertEquals(7, service.arrondirAuConditionnement(7, 1));
    }

    @Test
    @DisplayName("Un produit sous son seuil avec un stock correct reste en priorite faible")
    void seuilDAlerteDeclenchePrioriteFaible() {
        int[] ventes = new int[30];
        Arrays.fill(ventes, 1);
        // stock 20 -> couverture 20 j, mais seuil 25 : le produit est en alerte
        SuggestionReappro s = service.calculer(produit(20, 25, 3, 7, 1), ventes, 30, 1.65);
        assertEquals(PrioriteReappro.LOW, s.priorite());
    }

    @Test
    @DisplayName("L'explication contient les chiffres du calcul")
    void explicationLisible() {
        int[] ventes = new int[30];
        Arrays.fill(ventes, 2);
        SuggestionReappro s = service.calculer(produit(3, 2, 5, 10, 4), ventes, 30, 1.65);
        assertTrue(s.explication().contains("60 u"), s.explication());
        assertTrue(s.explication().contains("2,0 u/j"), s.explication());
        assertTrue(s.explication().contains("Commander 28 u"), s.explication());
    }
}
