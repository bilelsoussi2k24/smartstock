package com.smartstock;

import com.smartstock.model.Categorie;
import com.smartstock.model.Produit;
import com.smartstock.model.Vente;
import com.smartstock.service.ProduitService;
import com.smartstock.service.StockService;
import com.smartstock.service.VenteService;
import com.smartstock.storage.CsvStorage;
import com.smartstock.util.CsvUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests unitaires de la persistance CSV (sauvegarde, chargement, export).
 */
@DisplayName("CsvStorage - persistance locale")
class CsvStorageTest {

    @TempDir
    Path dossier;

    private ProduitService produitService;
    private StockService stockService;
    private VenteService venteService;

    @BeforeEach
    void setUp() {
        reinitialiserServices();
    }

    private void reinitialiserServices() {
        produitService = new ProduitService();
        stockService = new StockService(produitService);
        venteService = new VenteService(produitService, stockService);
    }

    private void assertMontant(String attendu, BigDecimal reel) {
        assertEquals(0, new BigDecimal(attendu).compareTo(reel),
                "Montant attendu : " + attendu + " mais obtenu : " + reel);
    }

    @Test
    @DisplayName("La sauvegarde puis le chargement restituent produits, stock et ventes")
    void sauvegarderPuisCharger_restaureLesDonnees() {
        Produit cafe = produitService.ajouterProduit(new Produit(
                "Café; \"moulu\"", Categorie.ALIMENTATION, new BigDecimal("8.000"), 20, 5));
        produitService.ajouterProduit(new Produit(
                "Sucre", Categorie.ALIMENTATION, new BigDecimal("1.500"), 10, 2));
        venteService.effectuerVente(cafe.getId(), 3);

        CsvStorage stockage = new CsvStorage(dossier);
        stockage.sauvegarder(produitService, venteService);

        reinitialiserServices();
        CsvStorage.RapportChargement rapport = stockage.charger(produitService, venteService);

        assertEquals(2, rapport.nombreProduits());
        assertEquals(1, rapport.nombreVentes());
        assertTrue(rapport.avertissements().isEmpty());
        assertEquals("Café; \"moulu\"", produitService.rechercherParId(1).getNom());
        assertEquals(17, stockService.quantiteDisponible(1));

        Vente vente = venteService.getHistorique().get(0);
        assertEquals(3, vente.getQuantiteTotale());
        assertMontant("24.00", vente.getTotal());
    }

    @Test
    @DisplayName("Charger un dossier absent n'est pas une erreur : le rapport est vide")
    void charger_dossierAbsent_retourneUnRapportVide() {
        CsvStorage stockage = new CsvStorage(dossier.resolve("inexistant"));

        CsvStorage.RapportChargement rapport = stockage.charger(produitService, venteService);

        assertTrue(rapport.aucuneDonnee());
        assertTrue(rapport.avertissements().isEmpty());
    }

    @Test
    @DisplayName("Une ligne corrompue est ignorée avec un avertissement, les autres sont chargées")
    void charger_lignesCorrompues_sontIgnoreesAvecAvertissement() throws IOException {
        Files.writeString(dossier.resolve(CsvStorage.FICHIER_PRODUITS),
                "id;nom;categorie;prixUnitaire;quantiteStock;seuilAlerte\n"
                        + "pas-un-id;Café;ALIMENTATION;2.500;10;3\n"
                        + "2;Thé;BOISSONS;1.500;5;1\n",
                StandardCharsets.UTF_8);

        CsvStorage stockage = new CsvStorage(dossier);
        CsvStorage.RapportChargement rapport = stockage.charger(produitService, venteService);

        assertEquals(1, rapport.nombreProduits());
        assertEquals(1, rapport.avertissements().size());
        assertEquals("Thé", produitService.rechercherParId(2).getNom());
    }

    @Test
    @DisplayName("La sauvegarde crée le dossier et les deux fichiers")
    void sauvegarder_creeLeDossierAutomatiquement() {
        CsvStorage stockage = new CsvStorage(dossier.resolve("data/nested"));

        stockage.sauvegarder(produitService, venteService);

        assertTrue(Files.exists(stockage.getDossier().resolve(CsvStorage.FICHIER_PRODUITS)));
        assertTrue(Files.exists(stockage.getDossier().resolve(CsvStorage.FICHIER_VENTES)));
    }

    @Test
    @DisplayName("Après un chargement, la numérotation reprend au-dessus du plus grand identifiant")
    void charger_puisAjouter_reprendLaNumerotation() {
        produitService.ajouterProduit(new Produit(
                "Café", Categorie.ALIMENTATION, new BigDecimal("8.000"), 20, 5));
        produitService.ajouterProduit(new Produit(
                "Sucre", Categorie.ALIMENTATION, new BigDecimal("1.500"), 10, 2));

        CsvStorage stockage = new CsvStorage(dossier);
        stockage.sauvegarder(produitService, venteService);

        reinitialiserServices();
        stockage.charger(produitService, venteService);

        Produit nouveau = produitService.ajouterProduit(new Produit(
                "Thé", Categorie.BOISSONS, new BigDecimal("3.000"), 5, 1));
        assertEquals(3, nouveau.getId());
    }

    @Test
    @DisplayName("Une vente reste lisible même si son produit n'est plus au catalogue")
    void chargerVentes_produitSupprime_resteLisible() throws IOException {
        Files.writeString(dossier.resolve(CsvStorage.FICHIER_VENTES),
                "idVente;date;idProduit;nomProduit;categorie;prixUnitaire;quantite\n"
                        + "1;2026-12-01T10:30;9;Produit disparu;HYGIENE;2.500;4\n",
                StandardCharsets.UTF_8);

        CsvStorage stockage = new CsvStorage(dossier);
        CsvStorage.RapportChargement rapport = stockage.charger(produitService, venteService);

        assertEquals(0, rapport.nombreProduits());
        assertEquals(1, rapport.nombreVentes());
        Vente vente = venteService.getHistorique().get(0);
        assertEquals("Produit disparu", vente.getLignes().get(0).getProduit().getNom());
        assertMontant("10.00", vente.getTotal());
    }

    @Test
    @DisplayName("L'export écrit les deux fichiers CSV dans le dossier choisi")
    void exporter_ecritLesFichiersDansLeDossierChoisi() {
        produitService.ajouterProduit(new Produit(
                "Café", Categorie.ALIMENTATION, new BigDecimal("8.000"), 20, 5));
        Path export = dossier.resolve("export/copie");

        new CsvStorage(dossier.resolve("data")).exporter(export, produitService, venteService);

        assertTrue(Files.exists(export.resolve(CsvStorage.FICHIER_PRODUITS)));
        assertTrue(Files.exists(export.resolve(CsvStorage.FICHIER_VENTES)));
    }

    @Test
    @DisplayName("CsvUtil conserve les guillemets, le séparateur et les sauts de ligne")
    void csvUtil_gereLesCaracteresSpeciaux() {
        List<String> valeurs = List.of("Café; \"spécial\"", "10", "ligne\nsuivante", "");

        List<String> relues = CsvUtil.decouper(CsvUtil.formaterLigne(valeurs));

        assertEquals(valeurs, relues);
    }
}
