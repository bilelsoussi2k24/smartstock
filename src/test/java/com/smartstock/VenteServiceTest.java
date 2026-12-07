package com.smartstock;

import com.smartstock.exception.DonneeInvalideException;
import com.smartstock.exception.ProduitIntrouvableException;
import com.smartstock.exception.StockInsuffisantException;
import com.smartstock.model.Categorie;
import com.smartstock.model.LigneVente;
import com.smartstock.model.Produit;
import com.smartstock.model.TableauDeBord;
import com.smartstock.model.Vente;
import com.smartstock.service.ProduitService;
import com.smartstock.service.StatistiqueService;
import com.smartstock.service.StockService;
import com.smartstock.service.VenteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests unitaires du service de ventes, du stock et des statistiques.
 */
@DisplayName("VenteService - ventes, stock et statistiques")
class VenteServiceTest {

    private ProduitService produitService;
    private StockService stockService;
    private VenteService venteService;
    private StatistiqueService statistiqueService;
    private Produit cafe;
    private Produit sucre;

    @BeforeEach
    void setUp() {
        produitService = new ProduitService();
        stockService = new StockService(produitService);
        venteService = new VenteService(produitService, stockService);
        statistiqueService = new StatistiqueService(venteService, produitService, stockService);

        cafe = produitService.ajouterProduit(
                new Produit("Café", Categorie.ALIMENTATION, new BigDecimal("8.000"), 20, 5));
        sucre = produitService.ajouterProduit(
                new Produit("Sucre", Categorie.ALIMENTATION, new BigDecimal("1.500"), 10, 2));
    }

    private void assertMontant(String attendu, BigDecimal reel) {
        assertEquals(0, new BigDecimal(attendu).compareTo(reel),
                "Montant attendu : " + attendu + " mais obtenu : " + reel);
    }

    @Test
    @DisplayName("Une vente décrémente le stock du produit vendu")
    void effectuerVente_diminueLeStock() {
        venteService.effectuerVente(cafe.getId(), 3);

        assertEquals(17, stockService.quantiteDisponible(cafe.getId()));
        assertEquals(10, stockService.quantiteDisponible(sucre.getId()));
    }

    @Test
    @DisplayName("Une vente avec plusieurs produits calcule le total correct")
    void effectuerVente_calculeLeTotal() {
        Vente vente = venteService.effectuerVente(Map.of(cafe.getId(), 3, sucre.getId(), 2));

        assertEquals(2, vente.getNombreLignes());
        assertEquals(5, vente.getQuantiteTotale());
        assertMontant("27.00", vente.getTotal());
        assertEquals(17, stockService.quantiteDisponible(cafe.getId()));
        assertEquals(8, stockService.quantiteDisponible(sucre.getId()));
    }

    @Test
    @DisplayName("La vente est enregistrée dans l'historique")
    void effectuerVente_enregistreDansLHistorique() {
        Vente vente = venteService.effectuerVente(cafe.getId(), 2);

        List<Vente> historique = venteService.getHistorique();

        assertEquals(1, historique.size());
        assertEquals(vente.getId(), historique.get(0).getId());
        assertMontant("16.00", historique.get(0).getTotal());
    }

    @Test
    @DisplayName("Le prix est figé dans la ligne de vente, même si le produit change ensuite")
    void effectuerVente_utiliseLePrixDuMoment() {
        Vente vente = venteService.effectuerVente(cafe.getId(), 1);
        cafe.setPrixUnitaire(new BigDecimal("12.000"));

        assertMontant("8.00", vente.getLignes().get(0).getTotal());
        assertMontant("8.00", vente.getTotal());
    }

    @Test
    @DisplayName("Une vente est refusée si le stock est insuffisant")
    void effectuerVente_refuseUnStockInsuffisant() {
        assertThrows(StockInsuffisantException.class, () -> venteService.effectuerVente(cafe.getId(), 21));

        assertEquals(20, stockService.quantiteDisponible(cafe.getId()));
        assertTrue(venteService.getHistorique().isEmpty());
    }

    @Test
    @DisplayName("Une vente est refusée si le produit n'existe pas")
    void effectuerVente_refuseUnProduitInconnu() {
        assertThrows(ProduitIntrouvableException.class, () -> venteService.effectuerVente(999, 1));
        assertTrue(venteService.getHistorique().isEmpty());
    }

    @Test
    @DisplayName("Une quantité nulle ou négative est refusée")
    void effectuerVente_refuseUneQuantiteNonPositive() {
        assertThrows(DonneeInvalideException.class, () -> venteService.effectuerVente(cafe.getId(), 0));
        assertThrows(DonneeInvalideException.class, () -> venteService.effectuerVente(cafe.getId(), -2));
        assertEquals(20, stockService.quantiteDisponible(cafe.getId()));
    }

    @Test
    @DisplayName("Un panier vide est refusé")
    void effectuerVente_refuseUnPanierVide() {
        assertThrows(DonneeInvalideException.class, () -> venteService.effectuerVente(Map.of()));
    }

    @Test
    @DisplayName("Une vente multi-produits est atomique : aucun stock modifié si une ligne échoue")
    void effectuerVente_estAtomique() {
        Map<Integer, Integer> panier = Map.of(cafe.getId(), 2, sucre.getId(), 50);

        assertThrows(StockInsuffisantException.class, () -> venteService.effectuerVente(panier));

        assertEquals(20, stockService.quantiteDisponible(cafe.getId()));
        assertEquals(10, stockService.quantiteDisponible(sucre.getId()));
        assertTrue(venteService.getHistorique().isEmpty());
    }

    @Test
    @DisplayName("Les entrées et sorties de stock mettent à jour la quantité et les alertes")
    void stock_entreeSortieEtAlertes() {
        stockService.sortieStock(cafe.getId(), 15);
        assertEquals(5, stockService.quantiteDisponible(cafe.getId()));
        assertTrue(stockService.produitsEnAlerte().stream().anyMatch(produit -> produit.getId() == cafe.getId()));

        stockService.entreeStock(cafe.getId(), 10);
        assertEquals(15, stockService.quantiteDisponible(cafe.getId()));
        assertFalse(stockService.produitsEnAlerte().stream().anyMatch(produit -> produit.getId() == cafe.getId()));

        assertThrows(StockInsuffisantException.class, () -> stockService.sortieStock(sucre.getId(), 11));
    }

    @Test
    @DisplayName("Les statistiques calculent le chiffre d'affaires et le panier moyen")
    void statistiques_calculentChiffreAffairesEtPanierMoyen() {
        venteService.effectuerVente(cafe.getId(), 3);
        venteService.effectuerVente(sucre.getId(), 2);

        assertEquals(2, statistiqueService.nombreVentes());
        assertEquals(5, statistiqueService.quantiteTotaleVendue());
        assertMontant("27.00", statistiqueService.chiffreAffairesTotal());
        assertMontant("13.50", statistiqueService.panierMoyen());
    }

    @Test
    @DisplayName("Le classement des produits les plus vendus est correct")
    void statistiques_classentLesProduitsLesPlusVendus() {
        venteService.effectuerVente(cafe.getId(), 4);
        venteService.effectuerVente(sucre.getId(), 7);

        Map<String, Integer> classement = statistiqueService.produitsLesPlusVendus(2);

        assertEquals(List.of("Sucre", "Café"), List.copyOf(classement.keySet()));
        assertEquals(7, classement.get("Sucre"));
        assertEquals(4, classement.get("Café"));
    }

    @Test
    @DisplayName("Le chiffre d'affaires par catégorie et la valeur du stock sont corrects")
    void statistiques_calculentCategoriesEtValeurStock() {
        venteService.effectuerVente(cafe.getId(), 2);

        Map<Categorie, BigDecimal> parCategorie = statistiqueService.chiffreAffairesParCategorie();
        assertMontant("16.00", parCategorie.get(Categorie.ALIMENTATION));
        // Stock restant : 18 cafés à 8,000 + 10 sucres à 1,500 = 159,00
        assertMontant("159.00", statistiqueService.valeurStock());
        assertEquals(0, statistiqueService.nombreProduitsEnAlerte());
    }

    @Test
    @DisplayName("Le total d'une vente est la somme des lignes")
    void vente_calculeLeTotalDesLignes() {
        Vente vente = new Vente(1, null);
        vente.ajouterLigne(new LigneVente(cafe, 2));
        vente.ajouterLigne(new LigneVente(cafe, 1));

        assertEquals(3, vente.getQuantiteTotale());
        assertMontant("24.00", vente.getTotal());
    }

    // ------------------------------------------------------------------
    // v2 : tableau de bord, restauration et cas limites
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Le tableau de bord regroupe tous les indicateurs")
    void tableauDeBord_regroupeLesIndicateurs() {
        venteService.effectuerVente(cafe.getId(), 3);
        venteService.effectuerVente(sucre.getId(), 2);
        stockService.definirQuantite(sucre.getId(), 0);

        TableauDeBord tableau = statistiqueService.tableauDeBord();

        assertEquals(2, tableau.nombreProduits());
        assertEquals(2, tableau.nombreVentes());
        assertMontant("27.00", tableau.chiffreAffaires());
        assertMontant("13.50", tableau.panierMoyen());
        assertEquals(5, tableau.quantiteVendue());
        assertMontant("136.00", tableau.valeurStock());
        assertEquals(1, tableau.produitsEnRupture().size());
        assertEquals("Sucre", tableau.produitsEnRupture().get(0).getNom());
        assertTrue(tableau.produitsStockFaible().isEmpty());
        assertEquals(List.of("Café", "Sucre"), List.copyOf(tableau.topProduits().keySet()));
    }

    @Test
    @DisplayName("Le tableau de bord sépare ruptures et stocks faibles")
    void tableauDeBord_separeRupturesEtStocksFaibles() {
        stockService.definirQuantite(cafe.getId(), 0);   // rupture
        stockService.definirQuantite(sucre.getId(), 1);  // faible (seuil 2)

        TableauDeBord tableau = statistiqueService.tableauDeBord();

        assertEquals(1, tableau.produitsEnRupture().size());
        assertEquals("Café", tableau.produitsEnRupture().get(0).getNom());
        assertEquals(1, tableau.produitsStockFaible().size());
        assertEquals("Sucre", tableau.produitsStockFaible().get(0).getNom());
    }

    @Test
    @DisplayName("Une vente restaurée conserve son identifiant et sa date, sans toucher au stock")
    void restaurerVente_conserveIdentifiantEtDate() {
        Vente vente = new Vente(5, LocalDateTime.of(2026, 12, 1, 10, 30));
        vente.ajouterLigne(new LigneVente(cafe, 2));

        venteService.restaurerVente(vente);

        assertEquals(1, venteService.nombreVentes());
        Vente restauree = venteService.getHistorique().get(0);
        assertEquals(5, restauree.getId());
        assertEquals(LocalDateTime.of(2026, 12, 1, 10, 30), restauree.getDate());
        assertEquals(20, stockService.quantiteDisponible(cafe.getId()));

        Vente suivante = venteService.effectuerVente(cafe.getId(), 1);
        assertEquals(6, suivante.getId());
    }

    @Test
    @DisplayName("La restauration refuse une vente vide ou déjà connue")
    void restaurerVente_refuseUneVenteVideOuUnDoublon() {
        assertThrows(DonneeInvalideException.class, () -> venteService.restaurerVente(new Vente(1, null)));
        assertThrows(DonneeInvalideException.class, () -> venteService.restaurerVente(null));

        Vente vente = new Vente(3, null);
        vente.ajouterLigne(new LigneVente(cafe, 1));
        venteService.restaurerVente(vente);

        assertThrows(DonneeInvalideException.class, () -> venteService.restaurerVente(vente));
        assertEquals(1, venteService.nombreVentes());
    }

    @Test
    @DisplayName("Les statistiques restent à zéro quand aucune vente n'existe")
    void statistiques_sansVente() {
        assertMontant("0.00", statistiqueService.chiffreAffairesTotal());
        assertMontant("0.00", statistiqueService.panierMoyen());
        assertEquals(0, statistiqueService.quantiteTotaleVendue());
        assertTrue(statistiqueService.produitsLesPlusVendus(5).isEmpty());
        assertTrue(statistiqueService.chiffreAffairesParCategorie().isEmpty());
        assertTrue(statistiqueService.tableauDeBord().topProduits().isEmpty());
    }

    @Test
    @DisplayName("Le classement des plus vendus respecte la limite demandée")
    void statistiques_limiteLeClassement() {
        venteService.effectuerVente(cafe.getId(), 10);
        venteService.effectuerVente(sucre.getId(), 5);
        Produit the = produitService.ajouterProduit(
                new Produit("Thé", Categorie.BOISSONS, new BigDecimal("3.000"), 10, 2));
        venteService.effectuerVente(the.getId(), 1);

        Map<String, Integer> top = statistiqueService.produitsLesPlusVendus(2);

        assertEquals(2, top.size());
        assertEquals(List.of("Café", "Sucre"), List.copyOf(top.keySet()));
        assertTrue(statistiqueService.produitsLesPlusVendus(0).isEmpty());
    }
}
