package com.smartstock.web;

import com.smartstock.entity.Categorie;
import com.smartstock.entity.Produit;
import com.smartstock.entity.Role;
import com.smartstock.entity.User;
import com.smartstock.repository.CategorieRepository;
import com.smartstock.repository.UserRepository;
import com.smartstock.web.dto.AIStockResponse;
import com.smartstock.web.dto.ProduitForm;
import com.smartstock.web.service.AIStockAssistantService;
import com.smartstock.web.service.ProduitService;
import com.smartstock.web.service.VenteService;
import com.smartstock.web.service.ai.AIStockNarrativeProvider;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifie que chaque intention de l'assistant repond a partir des donnees
 * reellement presentes en base (H2 en mode MySQL, migrations Flyway).
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AIStockAssistantServiceTest {

    @Autowired
    private AIStockAssistantService assistant;
    @Autowired
    private ProduitService produitService;
    @Autowired
    private VenteService venteService;
    @Autowired
    private CategorieRepository categories;
    @Autowired
    private UserRepository utilisateurs;
    @Autowired
    private AIStockNarrativeProvider narrateur;

    private Categorie categorie;

    @BeforeEach
    void preparer() {
        categorie = categories.save(new Categorie("Categorie assistant", "Tests de l'assistant"));
        utilisateurs.save(new User("vendeur_assistant", "x", "Vendeur Assistant", Role.EMPLOYEE));
    }

    private Produit produit(String nom, String prix, int stock, int seuil) {
        ProduitForm form = new ProduitForm();
        form.setNom(nom);
        form.setCategorieId(categorie.getId());
        form.setPrixUnitaire(new BigDecimal(prix));
        form.setQuantiteStock(stock);
        form.setSeuilAlerte(seuil);
        form.setLeadTimeDays(7);
        form.setCoverageDays(14);
        form.setPackSize(1);
        return produitService.ajouter(form);
    }

    @Test
    @DisplayName("Le nombre de produits vient de la base")
    void nombreDeProduits() {
        produit("Riz assistant", "1.20", 10, 3);
        produit("Huile assistant", "8.50", 4, 2);

        AIStockResponse reponse = assistant.repondre("Combien de produits avons-nous actuellement ?");

        assertEquals("NOMBRE_PRODUITS", reponse.intention());
        assertTrue(reponse.texte().contains("2 produit"), reponse.texte());
        assertTrue(reponse.hasTable());
    }

    @Test
    @DisplayName("Les ruptures listees sont exactement celles de la base")
    void produitsEnRupture() {
        produit("Produit disponible", "2.00", 8, 2);
        produit("Produit en rupture", "3.00", 0, 2);

        AIStockResponse reponse = assistant.repondre("Quels produits sont en rupture de stock ?");

        assertEquals("RUPTURES", reponse.intention());
        assertTrue(reponse.texte().contains("1 produit(s)"));
        assertEquals(1, reponse.lignes().size());
        assertEquals("Produit en rupture", reponse.lignes().get(0).get(0));
        assertTrue(reponse.alertes().get(0).contains("Produit en rupture"));
    }

    @Test
    @DisplayName("Les produits sous le seuil minimum sont detectes")
    void produitsSousSeuil() {
        produit("Produit sous seuil", "4.00", 2, 5);
        produit("Produit au-dessus", "4.00", 9, 5);

        AIStockResponse reponse = assistant.repondre("Quels produits ont un stock inferieur au seuil minimum ?");

        assertEquals("SOUS_SEUIL", reponse.intention());
        assertEquals(1, reponse.lignes().size());
        assertEquals("Produit sous seuil", reponse.lignes().get(0).get(0));
    }

    @Test
    @DisplayName("Le produit le plus vendu est calcule sur les ventes reelles")
    void produitLePlusVendu() {
        Produit vedette = produit("Produit vedette", "5.00", 20, 3);
        produit("Produit discret", "5.00", 20, 3);
        venteService.enregistrer(List.of(vedette.getId()), List.of(3), "vendeur_assistant");

        AIStockResponse reponse = assistant.repondre("Quel est le produit le plus vendu ?");

        assertEquals("TOP_VENDUS", reponse.intention());
        assertTrue(reponse.texte().contains("Produit vedette"), reponse.texte());
        assertTrue(reponse.texte().contains("3 unite"), reponse.texte());
        assertEquals("Produit vedette", reponse.lignes().get(0).get(1));
    }

    @Test
    @DisplayName("La valeur du stock correspond au calcul prix x quantite")
    void valeurDuStock() {
        produit("Produit valeur", "2.50", 4, 1);

        AIStockResponse reponse = assistant.repondre("Quelle est la valeur totale du stock actuel ?");

        assertEquals("VALEUR_STOCK", reponse.intention());
        assertTrue(reponse.texte().contains("10,00 DT"), reponse.texte());
    }

    @Test
    @DisplayName("Les ventes de la semaine sont comptees depuis lundi")
    void ventesDeLaSemaine() {
        Produit p = produit("Produit semaine", "3.00", 10, 2);
        venteService.enregistrer(List.of(p.getId()), List.of(2), "vendeur_assistant");

        AIStockResponse reponse = assistant.repondre("Combien de ventes avons-nous realisees cette semaine ?");

        assertEquals("VENTES", reponse.intention());
        assertTrue(reponse.texte().contains("1 vente(s)"), reponse.texte());
        assertTrue(reponse.texte().contains("6,00 DT"), reponse.texte());
    }

    @Test
    @DisplayName("Les produits a faible rotation incluent les invendus en stock")
    void rotationFaible() {
        produit("Produit dormant", "6.00", 12, 2);

        AIStockResponse reponse = assistant.repondre("Quels produits ont une faible rotation ?");

        assertEquals("ROTATION_FAIBLE", reponse.intention());
        assertEquals("Produit dormant", reponse.lignes().get(0).get(0));
        assertTrue(reponse.texte().contains("1 produit(s)"));
    }

    @Test
    @DisplayName("Une question inconnue renvoie une aide, sans inventer de chiffres")
    void questionInconnue() {
        AIStockResponse reponse = assistant.repondre("Quel temps fait-il a Tunis ?");

        assertEquals("INCONNU", reponse.intention());
        assertTrue(reponse.texte().contains("Je n'ai pas reconnu"));
        assertFalse(reponse.suggestions().isEmpty());
        assertFalse(reponse.hasTable());
    }

    @Test
    @DisplayName("Une base vide est Signalee explicitement pour les ruptures")
    void baseSansProduit() {
        AIStockResponse reponse = assistant.repondre("Quels produits sont en rupture ?");

        assertEquals("RUPTURES", reponse.intention());
        assertTrue(reponse.texte().contains("Aucun produit"), reponse.texte());
        assertTrue(reponse.lignes().isEmpty());
    }

    @Test
    @DisplayName("Sans cle API, l'assistant fonctionne en local")
    void fonctionnementSansCleApi() {
        produit("Produit local", "2.00", 5, 1);

        assertFalse(narrateur.estConfigure(), "Aucune cle ne doit etre configuree dans les tests");
        AIStockResponse reponse = assistant.repondre("Donne-moi un resume general de l'etat du stock.");

        assertEquals("RESUME", reponse.intention());
        assertEquals("LOCAL", reponse.source());
        assertNotNull(reponse.texte());
    }

    @Test
    @DisplayName("Une question en anglais est reconnue")
    void questionEnAnglais() {
        produit("English product", "2.00", 0, 1);

        AIStockResponse reponse = assistant.repondre("Which products are out of stock?");

        assertEquals("RUPTURES", reponse.intention());
        assertEquals("English product", reponse.lignes().get(0).get(0));
    }
}
