package com.smartstock.web;

import com.smartstock.entity.Categorie;
import com.smartstock.entity.Produit;
import com.smartstock.entity.User;
import com.smartstock.entity.Vente;
import com.smartstock.exception.RegleMetierException;
import com.smartstock.repository.CategorieRepository;
import com.smartstock.repository.ProduitRepository;
import com.smartstock.repository.UserRepository;
import com.smartstock.web.dto.ProduitForm;
import com.smartstock.web.service.ProduitService;
import com.smartstock.web.service.StatistiqueService;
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

/** Tests d'integration de la couche web (services + JPA sur H2 en mode MySQL). */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SmartStockWebIntegrationTest {

    @Autowired
    private ProduitService produitService;
    @Autowired
    private VenteService venteService;
    @Autowired
    private StatistiqueService statistiqueService;
    @Autowired
    private CategorieRepository categories;
    @Autowired
    private ProduitRepository produits;
    @Autowired
    private UserRepository utilisateurs;

    private Categorie categorie;
    private Produit cafe;
    private Produit stylo;

    @BeforeEach
    void preparer() {
        categorie = categories.save(new Categorie("Test Alimentation", "Categorie de test"));
        cafe = produitService.ajouter(formulaire("Cafe test", categorie.getId(), "2.50", 10, 2));
        stylo = produitService.ajouter(formulaire("Stylo test", categorie.getId(), "1.00", 3, 1));
        utilisateurs.save(new User("vendeur_test", "x", "Vendeur Test", com.smartstock.entity.Role.ADMIN));
    }

    private ProduitForm formulaire(String nom, Long categorieId, String prix, int stock, int seuil) {
        ProduitForm form = new ProduitForm();
        form.setNom(nom);
        form.setCategorieId(categorieId);
        form.setPrixUnitaire(new BigDecimal(prix));
        form.setQuantiteStock(stock);
        form.setSeuilAlerte(seuil);
        return form;
    }

    @Test
    @DisplayName("Ajout d'un produit puis refus d'un doublon de nom")
    void ajoutProduitEtRefusDoublon() {
        Produit ajoute = produitService.ajouter(formulaire("Sucre test", categorie.getId(), "1.20", 5, 1));
        assertNotNull(ajoute.getId());
        assertEquals(5, ajoute.getQuantiteStock());

        RegleMetierException erreur = assertThrows(RegleMetierException.class,
                () -> produitService.ajouter(formulaire("Sucre test", categorie.getId(), "1.30", 2, 1)));
        assertTrue(erreur.getMessage().contains("existe deja"));
    }

    @Test
    @DisplayName("Une vente decremente le stock et calcule le total")
    void venteDecrementeStock() {
        Vente vente = venteService.enregistrer(List.of(cafe.getId(), stylo.getId()),
                List.of(2, 1), "vendeur_test");

        assertEquals(new BigDecimal("6.00"), vente.getTotal());
        assertEquals(8, produits.findById(cafe.getId()).orElseThrow().getQuantiteStock());
        assertEquals(2, produits.findById(stylo.getId()).orElseThrow().getQuantiteStock());
        assertEquals(1, statistiqueService.nombreVentes());
        assertEquals(new BigDecimal("6.00"), statistiqueService.chiffreAffaires());
    }

    @Test
    @DisplayName("Stock insuffisant : aucune quantite n'est modifiee")
    void venteStockInsuffisantAnnuleTout() {
        RegleMetierException erreur = assertThrows(RegleMetierException.class,
                () -> venteService.enregistrer(List.of(cafe.getId(), stylo.getId()),
                        List.of(2, 10), "vendeur_test"));

        assertTrue(erreur.getMessage().contains("Stock insuffisant"));
        assertEquals(10, produits.findById(cafe.getId()).orElseThrow().getQuantiteStock());
        assertEquals(0, statistiqueService.nombreVentes());
    }

    @Test
    @DisplayName("Un produit deja vendu ne peut pas etre supprime")
    void suppressionProduitVenduRefusee() {
        venteService.enregistrer(List.of(cafe.getId()), List.of(1), "vendeur_test");

        RegleMetierException erreur = assertThrows(RegleMetierException.class,
                () -> produitService.supprimer(cafe.getId()));
        assertTrue(erreur.getMessage().contains("Suppression impossible"));
    }

    @Test
    @DisplayName("Un produit sans mouvement ni vente peut etre supprime")
    void suppressionProduitLibre() {
        // Stock 0 : aucun mouvement STOCK_INITIAL n'est cree, la suppression reste possible.
        Produit vide = produitService.ajouter(formulaire("Produit vide", categorie.getId(), "1.10", 0, 0));
        produitService.supprimer(vide.getId());
        assertTrue(produits.findById(vide.getId()).isEmpty());
    }

    @Test
    @DisplayName("Un produit avec un mouvement de stock ne peut pas etre supprime")
    void suppressionProduitAvecMouvementRefusee() {
        RegleMetierException erreur = assertThrows(RegleMetierException.class,
                () -> produitService.supprimer(stylo.getId()));
        assertTrue(erreur.getMessage().contains("mouvement"));
    }

    @Test
    @DisplayName("Valeur du stock et alertes calculees sur les vraies donnees")
    void valeurStockEtAlertes() {
        // 10 x 2.50 + 3 x 1.00 = 28.00
        assertEquals(0, new BigDecimal("28.00").compareTo(produitService.valeurStock()));
        // stylo : stock 3 > seuil 1 -> pas d'alerte ; cafe : stock 10 > seuil 2 -> pas d'alerte
        assertTrue(produitService.stockFaible().isEmpty());
        assertTrue(produitService.enRupture().isEmpty());

        venteService.enregistrer(List.of(stylo.getId()), List.of(2), "vendeur_test");
        // stylo : stock 1 <= seuil 1 -> alerte
        assertEquals(1, produitService.stockFaible().size());
    }
}
