package com.smartstock;

import com.smartstock.exception.DonneeInvalideException;
import com.smartstock.exception.ProduitIntrouvableException;
import com.smartstock.model.Categorie;
import com.smartstock.model.Produit;
import com.smartstock.service.ProduitService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests unitaires du service de gestion des produits.
 */
@DisplayName("ProduitService - gestion du catalogue")
class ProduitServiceTest {

    private ProduitService produitService;

    @BeforeEach
    void setUp() {
        produitService = new ProduitService();
    }

    private Produit creerProduit(String nom) {
        return new Produit(nom, Categorie.ALIMENTATION, new BigDecimal("2.500"), 10, 3);
    }

    private List<String> noms(List<Produit> produits) {
        return produits.stream().map(Produit::getNom).toList();
    }

    @Test
    @DisplayName("L'ajout attribue des identifiants croissants")
    void ajouterProduit_attribueDesIdentifiantsCroissants() {
        Produit premier = produitService.ajouterProduit(creerProduit("Café"));
        Produit second = produitService.ajouterProduit(creerProduit("Thé"));

        assertEquals(1, premier.getId());
        assertEquals(2, second.getId());
        assertEquals(2, produitService.nombreProduits());
    }

    @Test
    @DisplayName("L'ajout refuse un nom déjà utilisé, sans tenir compte de la casse")
    void ajouterProduit_refuseUnNomDejaUtilise() {
        produitService.ajouterProduit(creerProduit("Café"));

        assertThrows(DonneeInvalideException.class,
                () -> produitService.ajouterProduit(creerProduit("  café  ")));
        assertEquals(1, produitService.nombreProduits());
    }

    @Test
    @DisplayName("Un produit avec un nom vide est refusé dès sa construction")
    void ajouterProduit_refuseUnNomVide() {
        assertThrows(DonneeInvalideException.class, () -> creerProduit("   "));
    }

    @Test
    @DisplayName("Un prix négatif est refusé")
    void ajouterProduit_refuseUnPrixNegatif() {
        assertThrows(DonneeInvalideException.class,
                () -> new Produit("Sucre", Categorie.ALIMENTATION, new BigDecimal("-1.00"), 5, 1));
    }

    @Test
    @DisplayName("Une quantité de stock négative est refusée")
    void ajouterProduit_refuseUneQuantiteNegative() {
        assertThrows(DonneeInvalideException.class,
                () -> new Produit("Sucre", Categorie.ALIMENTATION, new BigDecimal("1.00"), -2, 1));
    }

    @Test
    @DisplayName("La recherche par identifiant retourne le bon produit")
    void rechercherParId_retourneLeProduit() {
        Produit cafe = produitService.ajouterProduit(creerProduit("Café"));

        Produit trouve = produitService.rechercherParId(cafe.getId());

        assertEquals("Café", trouve.getNom());
        assertEquals(Categorie.ALIMENTATION, trouve.getCategorie());
    }

    @Test
    @DisplayName("La recherche par identifiant échoue si le produit n'existe pas")
    void rechercherParId_leveUneExceptionSiLeProduitNExistePas() {
        assertThrows(ProduitIntrouvableException.class, () -> produitService.rechercherParId(999));
    }

    @Test
    @DisplayName("La liste est triée par nom, sans tenir compte de la casse")
    void listerProduits_trieParNom() {
        produitService.ajouterProduit(creerProduit("Thé"));
        produitService.ajouterProduit(creerProduit("café"));
        produitService.ajouterProduit(creerProduit("Biscuit"));

        List<String> noms = noms(produitService.listerProduits());

        assertEquals(List.of("Biscuit", "café", "Thé"), noms);
    }

    @Test
    @DisplayName("La recherche par nom trouve les correspondances partielles")
    void rechercherParNom_ignoreLaCasse() {
        produitService.ajouterProduit(creerProduit("Café moulu"));
        produitService.ajouterProduit(creerProduit("Thé vert"));
        produitService.ajouterProduit(creerProduit("Café en grain"));

        List<Produit> resultats = produitService.rechercherParNom("CAFÉ");

        assertEquals(2, resultats.size());
        assertTrue(resultats.stream().allMatch(produit -> produit.getNom().startsWith("Café")));
    }

    @Test
    @DisplayName("La recherche par catégorie filtre correctement")
    void rechercherParCategorie_filtreLesProduits() {
        produitService.ajouterProduit(creerProduit("Café"));
        produitService.ajouterProduit(new Produit("Savon", Categorie.HYGIENE, new BigDecimal("1.200"), 8, 2));

        List<Produit> hygiene = produitService.rechercherParCategorie(Categorie.HYGIENE);

        assertEquals(1, hygiene.size());
        assertEquals("Savon", hygiene.get(0).getNom());
    }

    @Test
    @DisplayName("La modification met à jour les informations du produit")
    void modifierProduit_metAJourLesInformations() {
        Produit produit = produitService.ajouterProduit(creerProduit("Café"));

        Produit modifie = produitService.modifierProduit(
                produit.getId(), "Café arabica", Categorie.BOISSONS, new BigDecimal("9.900"), 5);

        assertEquals("Café arabica", modifie.getNom());
        assertEquals(Categorie.BOISSONS, modifie.getCategorie());
        assertEquals(0, modifie.getPrixUnitaire().compareTo(new BigDecimal("9.90")));
        assertEquals(5, modifie.getSeuilAlerte());
    }

    @Test
    @DisplayName("La modification refuse de prendre le nom d'un autre produit")
    void modifierProduit_refuseUnNomDejaPris() {
        produitService.ajouterProduit(creerProduit("Café"));
        Produit the = produitService.ajouterProduit(creerProduit("Thé"));

        assertThrows(DonneeInvalideException.class, () -> produitService.modifierProduit(
                the.getId(), "café", Categorie.BOISSONS, new BigDecimal("3.000"), 1));
    }

    @Test
    @DisplayName("La modification d'un prix négatif est refusée")
    void modifierProduit_refuseUnPrixNegatif() {
        Produit produit = produitService.ajouterProduit(creerProduit("Café"));

        assertThrows(DonneeInvalideException.class, () -> produitService.modifierProduit(
                produit.getId(), "Café", Categorie.ALIMENTATION, new BigDecimal("-0.500"), 3));
    }

    @Test
    @DisplayName("La suppression retire le produit du catalogue")
    void supprimerProduit_retireLeProduit() {
        Produit produit = produitService.ajouterProduit(creerProduit("Café"));

        produitService.supprimerProduit(produit.getId());

        assertEquals(0, produitService.nombreProduits());
        assertThrows(ProduitIntrouvableException.class, () -> produitService.rechercherParId(produit.getId()));
    }

    @Test
    @DisplayName("La suppression d'un produit inexistant échoue")
    void supprimerProduit_leveUneExceptionSiLeProduitNExistePas() {
        assertThrows(ProduitIntrouvableException.class, () -> produitService.supprimerProduit(42));
    }

    @Test
    @DisplayName("Un produit est en alerte quand son stock atteint le seuil")
    void estEnAlerte_quandLeStockAtteintLeSeuil() {
        Produit produit = new Produit("Café", Categorie.ALIMENTATION, new BigDecimal("2.500"), 3, 3);

        assertTrue(produit.estEnAlerte());

        produit.setQuantiteStock(4);
        assertFalse(produit.estEnAlerte());
    }

    // ------------------------------------------------------------------
    // v2 : tris, top produits et restauration
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Le tri par prix respecte l'ordre croissant et décroissant")
    void listerProduitsTriesParPrix_respecteLesDeuxOrdres() {
        produitService.ajouterProduit(new Produit("Café", Categorie.ALIMENTATION, new BigDecimal("8.000"), 10, 3));
        produitService.ajouterProduit(new Produit("Savon", Categorie.HYGIENE, new BigDecimal("1.200"), 10, 3));
        produitService.ajouterProduit(
                new Produit("Casque", Categorie.ELECTRONIQUE, new BigDecimal("45.000"), 10, 3));

        assertEquals(List.of("Savon", "Café", "Casque"),
                noms(produitService.listerProduitsTriesParPrix(true)));
        assertEquals(List.of("Casque", "Café", "Savon"),
                noms(produitService.listerProduitsTriesParPrix(false)));
    }

    @Test
    @DisplayName("Le tri par quantité respecte l'ordre croissant et décroissant")
    void listerProduitsTriesParQuantite_respecteLesDeuxOrdres() {
        produitService.ajouterProduit(new Produit("Café", Categorie.ALIMENTATION, new BigDecimal("8.000"), 12, 3));
        produitService.ajouterProduit(new Produit("Savon", Categorie.HYGIENE, new BigDecimal("1.200"), 2, 3));
        produitService.ajouterProduit(
                new Produit("Casque", Categorie.ELECTRONIQUE, new BigDecimal("45.000"), 30, 3));

        assertEquals(List.of("Savon", "Café", "Casque"),
                noms(produitService.listerProduitsTriesParQuantite(true)));
        assertEquals(List.of("Casque", "Café", "Savon"),
                noms(produitService.listerProduitsTriesParQuantite(false)));
    }

    @Test
    @DisplayName("Les tops chers / moins chers respectent la limite demandée")
    void produitsLesPlusChersEtMoinsChers_respectentLaLimite() {
        produitService.ajouterProduit(new Produit("Café", Categorie.ALIMENTATION, new BigDecimal("8.000"), 10, 3));
        produitService.ajouterProduit(new Produit("Savon", Categorie.HYGIENE, new BigDecimal("1.200"), 10, 3));
        produitService.ajouterProduit(
                new Produit("Casque", Categorie.ELECTRONIQUE, new BigDecimal("45.000"), 10, 3));

        assertEquals(List.of("Casque", "Café"), noms(produitService.produitsLesPlusChers(2)));
        assertEquals(List.of("Savon", "Café"), noms(produitService.produitsLesMoinsChers(2)));
        assertEquals(3, produitService.produitsLesPlusChers(10).size());
        assertTrue(produitService.produitsLesPlusChers(0).isEmpty());
    }

    @Test
    @DisplayName("La restauration conserve l'identifiant et décale la numérotation")
    void restaurerProduit_conserveLIdentifiantEtAvanceLaNumerotation() {
        produitService.restaurerProduit(7, "Café", Categorie.ALIMENTATION, new BigDecimal("2.500"), 10, 3);

        assertEquals("Café", produitService.rechercherParId(7).getNom());
        assertEquals(10, produitService.rechercherParId(7).getQuantiteStock());

        Produit nouveau = produitService.ajouterProduit(
                new Produit("Thé", Categorie.BOISSONS, new BigDecimal("1.500"), 5, 1));
        assertEquals(8, nouveau.getId());
    }

    @Test
    @DisplayName("La restauration refuse un identifiant déjà utilisé")
    void restaurerProduit_refuseUnIdentifiantDejaUtilise() {
        produitService.restaurerProduit(1, "Café", Categorie.ALIMENTATION, new BigDecimal("2.500"), 10, 3);

        assertThrows(DonneeInvalideException.class, () -> produitService.restaurerProduit(
                1, "Autre", Categorie.AUTRE, new BigDecimal("1.000"), 1, 1));
        assertEquals(1, produitService.nombreProduits());
    }
}
