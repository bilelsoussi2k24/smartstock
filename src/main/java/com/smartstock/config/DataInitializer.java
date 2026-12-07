package com.smartstock.config;

import com.smartstock.entity.Categorie;
import com.smartstock.entity.LigneVente;
import com.smartstock.entity.MovementType;
import com.smartstock.entity.Produit;
import com.smartstock.entity.Role;
import com.smartstock.entity.User;
import com.smartstock.entity.Vente;
import com.smartstock.repository.CategorieRepository;
import com.smartstock.repository.ProduitRepository;
import com.smartstock.repository.UserRepository;
import com.smartstock.repository.VenteRepository;
import com.smartstock.web.service.StockMovementService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Cree les utilisateurs, categories, produits et ventes de demonstration
 * uniquement si la base est vide (aucune donnee existante n'est ecrasee).
 *
 * <p>Les produits et ventes crees ici alimentent aussi le journal des
 * mouvements, afin que la page « Mouvements » soit immediatement lisible
 * sur une installation neuve.</p>
 */
@Component
@ConditionalOnProperty(name = "smartstock.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository utilisateurs;
    private final CategorieRepository categories;
    private final ProduitRepository produits;
    private final VenteRepository ventes;
    private final PasswordEncoder encoder;
    private final StockMovementService mouvements;

    public DataInitializer(UserRepository utilisateurs, CategorieRepository categories,
                           ProduitRepository produits, VenteRepository ventes,
                           PasswordEncoder encoder, StockMovementService mouvements) {
        this.utilisateurs = utilisateurs;
        this.categories = categories;
        this.produits = produits;
        this.ventes = ventes;
        this.encoder = encoder;
        this.mouvements = mouvements;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (utilisateurs.count() == 0) {
            utilisateurs.save(new User("admin", encoder.encode("admin123"), "Bilel Soussi", Role.ADMIN));
            utilisateurs.save(new User("employe", encoder.encode("employe123"), "Employe SmartStock", Role.EMPLOYEE));
            log.info("Utilisateurs de demonstration crees (admin / employe).");
        }

        if (categories.count() == 0) {
            categories.save(new Categorie("Alimentation", "Produits alimentaires et epicerie"));
            categories.save(new Categorie("Boissons", "Eaux, jus et boissons diverses"));
            categories.save(new Categorie("Hygiene", "Produits d'hygiene et de soin"));
            categories.save(new Categorie("Electronique", "Accessoires informatiques et electronique"));
            categories.save(new Categorie("Quincaillerie", "Outils, visserie et petit equipement"));
            categories.save(new Categorie("Autre", "Articles divers"));
            log.info("6 categories de demonstration creees.");
        }

        if (produits.count() == 0) {
            List<Produit> liste = new ArrayList<>();
            liste.add(creer("Cafe 500g", "Alimentation", "8.50", 40, 10, 4, 14, 6));
            liste.add(creer("Sucre 1kg", "Alimentation", "1.50", 40, 15, 5, 21, 12));
            liste.add(creer("Huile 1L", "Alimentation", "9.80", 20, 8, 4, 14, 6));
            liste.add(creer("Eau minerale 1.5L", "Boissons", "0.65", 90, 30, 3, 14, 24));
            liste.add(creer("Jus d'orange 1L", "Boissons", "2.40", 45, 12, 5, 14, 12));
            liste.add(creer("Savon liquide", "Hygiene", "3.20", 18, 5, 7, 21, 6));
            liste.add(creer("Dentifrice", "Hygiene", "2.75", 6, 8, 6, 14, 6));
            liste.add(creer("Souris USB", "Electronique", "15.90", 12, 4, 10, 21, 1));
            liste.add(creer("Cle USB 32Go", "Electronique", "24.50", 5, 5, 12, 21, 1));
            liste.add(creer("Vis 4x40 (boite)", "Quincaillerie", "4.20", 30, 10, 5, 21, 10));
            liste.add(creer("Ampoule LED", "Quincaillerie", "5.60", 3, 10, 7, 14, 4));
            liste.add(creer("Cahier 200 pages", "Autre", "1.80", 50, 10, 4, 21, 10));
            produits.saveAll(liste);
            for (Produit produit : liste) {
                if (produit.getQuantiteStock() > 0) {
                    mouvements.enregistrer(produit, MovementType.STOCK_INITIAL,
                            produit.getQuantiteStock(), 0, produit.getQuantiteStock(),
                            "Stock initial (donnees de demonstration)", null);
                }
            }
            log.info("12 produits de demonstration crees (avec leur stock initial).");
        }

        if (ventes.count() == 0) {
            User vendeur = utilisateurs.findByUsername("admin").orElse(null);
            // Tri par id : l'ordre du seed doit etre deterministe (les index du plan s'y referent).
            List<Produit> catalogue = produits.findAll(
                    org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.ASC, "id"));
            if (catalogue.size() >= 12) {
                // 30 jours d'historique : chaque jour une vente composee de quelques lignes.
                // Ce jeu de donnees rend les statistiques et Smart Replenishment parlants
                // des la premiere installation (ventes regulieres, stocks qui baissent).
                for (int jour = 29; jour >= 0; jour--) {
                    List<int[]> lignes = new ArrayList<>();
                    lignes.add(new int[]{1, 1});   // Cafe : 1 par jour
                    lignes.add(new int[]{4, 2});   // Eau : 2 par jour
                    lignes.add(new int[]{2, 1});   // Sucre : 1 par jour
                    if (jour % 2 == 0) {
                        lignes.add(new int[]{3, 1});   // Huile
                        lignes.add(new int[]{5, 1});   // Jus
                        lignes.add(new int[]{12, 1});  // Cahier
                    }
                    if (jour % 3 == 0) {
                        lignes.add(new int[]{8, 1});   // Souris USB
                        lignes.add(new int[]{10, 1});  // Vis
                    }
                    if (jour % 4 == 0) {
                        lignes.add(new int[]{7, 1});   // Dentifrice
                    }
                    if (jour % 5 == 0) {
                        lignes.add(new int[]{6, 1});   // Savon
                    }
                    if (jour % 6 == 0) {
                        lignes.add(new int[]{9, 1});   // Cle USB
                    }
                    venteDemo(vendeur, catalogue, jour, lignes);
                }
                log.info("30 ventes de demonstration creees (historique de 30 jours).");
            }
        }
    }

    private Produit creer(String nom, String categorie, String prix, int stock, int seuil,
                          int delai, int couverture, int pack) {
        Categorie cat = categories.findByNomIgnoreCase(categorie).orElseThrow();
        Produit produit = new Produit(nom, cat, new BigDecimal(prix), stock, seuil);
        produit.setLeadTimeDays(delai);
        produit.setCoverageDays(couverture);
        produit.setPackSize(pack);
        return produit;
    }

    private void venteDemo(User vendeur, List<Produit> catalogue, int joursAvant, List<int[]> lignes) {
        Vente vente = new Vente();
        vente.setDate(LocalDateTime.now().minusDays(joursAvant).withHour(10).withMinute(30));
        vente.setVendeur(vendeur);

        List<Produit> produitsVendus = new ArrayList<>();
        List<int[]> stocks = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (int[] plan : lignes) {
            Produit produit = catalogue.get(plan[0] - 1);
            int quantite = plan[1];
            int stockAvant = produit.getQuantiteStock();
            if (stockAvant < quantite) {
                continue; // jamais de vente au-dela du stock disponible, meme en demonstration
            }
            int stockApres = stockAvant - quantite;
            produit.setQuantiteStock(stockApres);
            produits.save(produit);

            LigneVente ligne = new LigneVente(produit, quantite, produit.getPrixUnitaire());
            vente.ajouterLigne(ligne);
            total = total.add(ligne.getTotal());
            produitsVendus.add(produit);
            stocks.add(new int[]{quantite, stockAvant, stockApres});
        }
        if (produitsVendus.isEmpty()) {
            return;
        }
        vente.setTotal(total.setScale(2, RoundingMode.HALF_UP));

        Vente enregistree = ventes.save(vente);
        for (int i = 0; i < produitsVendus.size(); i++) {
            int[] stock = stocks.get(i);
            mouvements.enregistrer(produitsVendus.get(i), MovementType.SALE, stock[0],
                    stock[1], stock[2], "Vente #" + enregistree.getId(), enregistree);
        }
    }
}
