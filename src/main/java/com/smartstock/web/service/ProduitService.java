package com.smartstock.web.service;

import com.smartstock.entity.Categorie;
import com.smartstock.entity.MovementType;
import com.smartstock.entity.Produit;
import com.smartstock.exception.RegleMetierException;
import com.smartstock.exception.RessourceIntrouvableException;
import com.smartstock.repository.CategorieRepository;
import com.smartstock.repository.ProduitRepository;
import com.smartstock.web.dto.ProduitForm;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Catalogue produits.
 *
 * <p>Toute ecriture du stock passe ici et laisse une trace dans le journal des
 * mouvements : creation (STOCK_INITIAL), ajustement depuis la fiche produit
 * (ADJUSTMENT) et entree de marchandise (PURCHASE). Les ventes sont gerees
 * par {@link VenteService}.</p>
 */
@Service
@Transactional(readOnly = true)
public class ProduitService {

    private final ProduitRepository produits;
    private final CategorieRepository categories;
    private final StockMovementService mouvements;

    public ProduitService(ProduitRepository produits, CategorieRepository categories,
                          StockMovementService mouvements) {
        this.produits = produits;
        this.categories = categories;
        this.mouvements = mouvements;
    }

    /**
     * Recherche + filtre + tri, exactement les fonctions du catalogue console.
     *
     * @param recherche   texte cherche dans le nom (peut etre vide)
     * @param categorieId filtre par categorie (peut etre null)
     * @param tri         nom | prix-asc | prix-desc | stock-asc | stock-desc
     */
    public List<Produit> rechercher(String recherche, Long categorieId, String tri) {
        String motCle = recherche == null ? "" : recherche.trim().toLowerCase(Locale.FRENCH);
        Comparator<Produit> comparateur = switch (tri == null ? "nom" : tri) {
            case "prix-asc" -> Comparator.comparing(Produit::getPrixUnitaire);
            case "prix-desc" -> Comparator.comparing(Produit::getPrixUnitaire).reversed();
            case "stock-asc" -> Comparator.comparingInt(Produit::getQuantiteStock);
            case "stock-desc" -> Comparator.comparingInt(Produit::getQuantiteStock).reversed();
            case "categorie" -> Comparator.comparing(p -> p.getCategorie().getNom());
            default -> Comparator.comparing(p -> p.getNom().toLowerCase(Locale.FRENCH));
        };
        return produits.findAll().stream()
                .filter(p -> motCle.isEmpty() || p.getNom().toLowerCase(Locale.FRENCH).contains(motCle))
                .filter(p -> categorieId == null || p.getCategorie().getId().equals(categorieId))
                .sorted(comparateur)
                .toList();
    }

    public List<Produit> lister() {
        return produits.findAllTriesParNom();
    }

    public Produit trouver(Long id) {
        return produits.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Produit introuvable (id " + id + ")."));
    }

    public ProduitForm versFormulaire(Long id) {
        Produit produit = trouver(id);
        ProduitForm form = new ProduitForm();
        form.setId(produit.getId());
        form.setNom(produit.getNom());
        form.setCategorieId(produit.getCategorie().getId());
        form.setPrixUnitaire(produit.getPrixUnitaire());
        form.setQuantiteStock(produit.getQuantiteStock());
        form.setSeuilAlerte(produit.getSeuilAlerte());
        form.setLeadTimeDays(produit.getLeadTimeDays());
        form.setCoverageDays(produit.getCoverageDays());
        form.setPackSize(produit.getPackSize());
        return form;
    }

    @Transactional
    public Produit ajouter(ProduitForm form) {
        verifierNomLibre(form.getNom(), null);
        Produit produit = new Produit();
        appliquer(produit, form);
        Produit enregistre = produits.save(produit);
        if (enregistre.getQuantiteStock() > 0) {
            mouvements.enregistrer(enregistre, MovementType.STOCK_INITIAL,
                    enregistre.getQuantiteStock(), 0, enregistre.getQuantiteStock(),
                    "Stock initial a la creation du produit", null);
        }
        return enregistre;
    }

    @Transactional
    public Produit modifier(Long id, ProduitForm form) {
        Produit produit = trouver(id);
        verifierNomLibre(form.getNom(), id);
        int stockAvant = produit.getQuantiteStock();
        appliquer(produit, form);
        int stockApres = produit.getQuantiteStock();
        Produit enregistre = produits.save(produit);
        if (stockAvant != stockApres) {
            mouvements.enregistrer(enregistre, MovementType.ADJUSTMENT,
                    Math.abs(stockApres - stockAvant), stockAvant, stockApres,
                    "Ajustement depuis la fiche produit", null);
        }
        return enregistre;
    }

    /**
     * Entree de marchandise (reception d'une commande fournisseur).
     * Le stock augmente et un mouvement PURCHASE est journalise.
     */
    @Transactional
    public Produit entreeStock(Long id, int quantite, String motif) {
        if (quantite <= 0) {
            throw new RegleMetierException("La quantite a ajouter doit etre superieure a 0.");
        }
        Produit produit = trouver(id);
        int stockAvant = produit.getQuantiteStock();
        int stockApres = stockAvant + quantite;
        produit.setQuantiteStock(stockApres);
        Produit enregistre = produits.save(produit);
        String raison = (motif == null || motif.isBlank()) ? "Entree de stock" : motif.trim();
        mouvements.enregistrer(enregistre, MovementType.PURCHASE, quantite, stockAvant, stockApres, raison, null);
        return enregistre;
    }

    @Transactional
    public void supprimer(Long id) {
        Produit produit = trouver(id);
        long lignesDeVente = produits.countLignesVente(id);
        if (lignesDeVente > 0) {
            throw new RegleMetierException("Suppression impossible : « " + produit.getNom()
                    + " » apparait dans " + lignesDeVente
                    + " ligne(s) de vente. L'historique doit rester lisible.");
        }
        long mouvementsEnregistres = mouvements.compterPourProduit(id);
        if (mouvementsEnregistres > 0) {
            throw new RegleMetierException("Suppression impossible : « " + produit.getNom()
                    + " » possede " + mouvementsEnregistres
                    + " mouvement(s) de stock. Le journal doit rester coherent.");
        }
        produits.delete(produit);
    }

    public long compter() {
        return produits.count();
    }

    public BigDecimal valeurStock() {
        return produits.findAll().stream()
                .map(Produit::getValeurStock)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public List<Produit> enRupture() {
        return produits.findByQuantiteStock(0);
    }

    public List<Produit> stockFaible() {
        return produits.findStockFaible();
    }

    private void appliquer(Produit produit, ProduitForm form) {
        Categorie categorie = categories.findById(form.getCategorieId())
                .orElseThrow(() -> new RessourceIntrouvableException("Categorie introuvable."));
        produit.setNom(form.getNom().trim());
        produit.setCategorie(categorie);
        produit.setPrixUnitaire(form.getPrixUnitaire());
        produit.setQuantiteStock(Math.max(0, form.getQuantiteStock()));
        produit.setSeuilAlerte(form.getSeuilAlerte());
        produit.setLeadTimeDays(form.getLeadTimeDays() > 0 ? form.getLeadTimeDays() : 3);
        produit.setCoverageDays(form.getCoverageDays() > 0 ? form.getCoverageDays() : 14);
        produit.setPackSize(form.getPackSize() > 0 ? form.getPackSize() : 1);
    }

    private void verifierNomLibre(String nom, Long idIgnore) {
        produits.findByNomIgnoreCase(nom.trim()).ifPresent(autre -> {
            if (idIgnore == null || !autre.getId().equals(idIgnore)) {
                throw new RegleMetierException("Un produit nomme « " + nom.trim() + " » existe deja.");
            }
        });
    }
}
