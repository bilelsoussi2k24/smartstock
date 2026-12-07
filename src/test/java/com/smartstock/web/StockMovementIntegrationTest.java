package com.smartstock.web;

import com.smartstock.entity.Categorie;
import com.smartstock.entity.MovementType;
import com.smartstock.entity.Produit;
import com.smartstock.entity.StatutVente;
import com.smartstock.entity.StockMovement;
import com.smartstock.entity.User;
import com.smartstock.entity.Vente;
import com.smartstock.exception.RegleMetierException;
import com.smartstock.repository.CategorieRepository;
import com.smartstock.repository.ProduitRepository;
import com.smartstock.repository.StockMovementRepository;
import com.smartstock.repository.UserRepository;
import com.smartstock.web.dto.ProduitForm;
import com.smartstock.web.service.ProduitService;
import com.smartstock.web.service.StockMovementService;
import com.smartstock.web.service.VenteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests d'integration du journal : chaque operation metier doit produire un
 * mouvement coherent, et une operation refusee ne doit rien laisser derriere elle.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class StockMovementIntegrationTest {

    @Autowired
    private ProduitService produitService;
    @Autowired
    private VenteService venteService;
    @Autowired
    private StockMovementService mouvementService;
    @Autowired
    private StockMovementRepository mouvements;
    @Autowired
    private ProduitRepository produits;
    @Autowired
    private CategorieRepository categories;
    @Autowired
    private UserRepository utilisateurs;

    private Produit cafe;

    @BeforeEach
    void preparer() {
        Categorie categorie = categories.save(new Categorie("Categorie mouvements", "Test"));
        cafe = produitService.ajouter(formulaire("Cafe mouvements", categorie.getId(), "2.50", 10, 2));
        utilisateurs.save(new User("caissier_test", "x", "Caissier Test", com.smartstock.entity.Role.EMPLOYEE));
    }

    private ProduitForm formulaire(String nom, Long categorieId, String prix, int stock, int seuil) {
        ProduitForm form = new ProduitForm();
        form.setNom(nom);
        form.setCategorieId(categorieId);
        form.setPrixUnitaire(new BigDecimal(prix));
        form.setQuantiteStock(stock);
        form.setSeuilAlerte(seuil);
        form.setLeadTimeDays(4);
        form.setCoverageDays(14);
        form.setPackSize(6);
        return form;
    }

    private long mouvementsDuProduit() {
        return mouvementService.compterPourProduit(cafe.getId());
    }

    @Test
    @DisplayName("La creation d'un produit genere un mouvement STOCK_INITIAL")
    void creationGenereStockInitial() {
        List<StockMovement> journal = mouvementService.listerPourProduit(cafe.getId());
        assertEquals(1, journal.size());
        StockMovement m = journal.get(0);
        assertEquals(MovementType.STOCK_INITIAL, m.getType());
        assertEquals(10, m.getQuantite());
        assertEquals(0, m.getQuantiteAvant());
        assertEquals(10, m.getQuantiteApres());
        assertEquals(10, m.getVariation());
    }

    @Test
    @DisplayName("Une vente genere un mouvement SALE avec stock avant et apres")
    void venteGenereMouvementSale() {
        Vente vente = venteService.enregistrer(List.of(cafe.getId()), List.of(3), "caissier_test");

        StockMovement m = mouvementService.listerPourProduit(cafe.getId()).get(0);
        assertEquals(MovementType.SALE, m.getType());
        assertEquals(3, m.getQuantite());
        assertEquals(10, m.getQuantiteAvant());
        assertEquals(7, m.getQuantiteApres());
        assertEquals(-3, m.getVariation());
        assertNotNull(m.getVente());
        assertEquals(vente.getId(), m.getVente().getId());
        assertEquals("Vente #" + vente.getId(), m.getMotif());
    }

    @Test
    @DisplayName("Une entree de stock genere un mouvement PURCHASE")
    void entreeGenereMouvementPurchase() {
        produitService.entreeStock(cafe.getId(), 12, "Reception fournisseur");

        StockMovement m = mouvementService.listerPourProduit(cafe.getId()).get(0);
        assertEquals(MovementType.PURCHASE, m.getType());
        assertEquals(10, m.getQuantiteAvant());
        assertEquals(22, m.getQuantiteApres());
        assertEquals(12, m.getQuantite());
        assertEquals(22, produits.findById(cafe.getId()).orElseThrow().getQuantiteStock());
    }

    @Test
    @DisplayName("Un ajustement depuis la fiche produit est journalise")
    void ajustementGenereMouvementAdjustment() {
        ProduitForm form = formulaire("Cafe mouvements", cafe.getCategorie().getId(), "2.50", 4, 2);
        produitService.modifier(cafe.getId(), form);

        StockMovement m = mouvementService.listerPourProduit(cafe.getId()).get(0);
        assertEquals(MovementType.ADJUSTMENT, m.getType());
        assertEquals(6, m.getQuantite());
        assertEquals(10, m.getQuantiteAvant());
        assertEquals(4, m.getQuantiteApres());
    }

    @Test
    @DisplayName("Un retour remet le stock et refuse un deuxieme retour")
    void retourRemetLeStock() {
        Vente vente = venteService.enregistrer(List.of(cafe.getId()), List.of(4), "caissier_test");
        assertEquals(6, produits.findById(cafe.getId()).orElseThrow().getQuantiteStock());

        Vente retournee = venteService.retourner(vente.getId());
        assertEquals(StatutVente.RETOURNEE, retournee.getStatut());
        assertEquals(10, produits.findById(cafe.getId()).orElseThrow().getQuantiteStock());

        StockMovement retour = mouvementService.listerPourProduit(cafe.getId()).get(0);
        assertEquals(MovementType.RETURN, retour.getType());
        assertEquals(4, retour.getQuantite());
        assertEquals(6, retour.getQuantiteAvant());
        assertEquals(10, retour.getQuantiteApres());

        RegleMetierException erreur = assertThrows(RegleMetierException.class,
                () -> venteService.retourner(vente.getId()));
        assertTrue(erreur.getMessage().contains("deja"));
    }

    @Test
    @DisplayName("Une vente refusee ne laisse aucun mouvement")
    void venteRefuseeAucunMouvement() {
        long avant = mouvementsDuProduit();
        assertThrows(RegleMetierException.class,
                () -> venteService.enregistrer(List.of(cafe.getId()), List.of(99), "caissier_test"));
        assertEquals(avant, mouvementsDuProduit());
        assertEquals(10, produits.findById(cafe.getId()).orElseThrow().getQuantiteStock());
    }

    @Test
    @DisplayName("Le stock courant est toujours egal a la somme des mouvements")
    void coherenceStockEtMouvements() {
        produitService.entreeStock(cafe.getId(), 5, "Achat");
        Vente vente = venteService.enregistrer(List.of(cafe.getId()), List.of(2), "caissier_test");
        produitService.entreeStock(cafe.getId(), 1, "Retour fournisseur partiel");
        venteService.retourner(vente.getId());

        int somme = mouvementService.listerPourProduit(cafe.getId()).stream()
                .mapToInt(StockMovement::getVariation)
                .sum();
        assertEquals(16, somme, "10 + 5 - 2 + 1 + 2 = 16");
        assertEquals(somme, produits.findById(cafe.getId()).orElseThrow().getQuantiteStock());
    }

    @Test
    @DisplayName("Un mouvement incoherent est refuse par le service")
    void mouvementIncoherentRefuse() {
        assertThrows(RegleMetierException.class, () -> mouvementService.enregistrer(
                cafe, MovementType.PURCHASE, 5, 10, 12, "Incoherent", null));
        assertThrows(RegleMetierException.class, () -> mouvementService.enregistrer(
                cafe, MovementType.SALE, 20, 10, 0, "Stock negatif", null));
    }

    @Test
    @DisplayName("Un produit avec mouvements ne peut pas etre supprime")
    void suppressionRefuseeAvecMouvements() {
        RegleMetierException erreur = assertThrows(RegleMetierException.class,
                () -> produitService.supprimer(cafe.getId()));
        assertTrue(erreur.getMessage().contains("mouvement"));
    }
}
