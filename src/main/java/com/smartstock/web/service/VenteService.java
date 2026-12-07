package com.smartstock.web.service;

import com.smartstock.entity.LigneVente;
import com.smartstock.entity.MovementType;
import com.smartstock.entity.Produit;
import com.smartstock.entity.StatutVente;
import com.smartstock.entity.User;
import com.smartstock.entity.Vente;
import com.smartstock.exception.RegleMetierException;
import com.smartstock.exception.RessourceIntrouvableException;
import com.smartstock.repository.ProduitRepository;
import com.smartstock.repository.UserRepository;
import com.smartstock.repository.VenteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Enregistrement, consultation et retour des ventes.
 *
 * <p>Comme dans la version console, une vente est « tout ou rien » : toutes les
 * lignes sont verifiees avant que le stock ne soit modifie. La methode est
 * transactionnelle, donc une erreur annule aussi les decrements deja faits.</p>
 *
 * <p>Chaque ligne vendue cree un mouvement {@code SALE} avec le stock avant et
 * apres : le journal explique donc chaque sortie. Une vente peut etre retournee
 * en entier une seule fois ; les quantites reviennent en stock avec un mouvement
 * {@code RETURN} et la vente ne compte plus dans le chiffre d'affaires.</p>
 */
@Service
public class VenteService {

    private final VenteRepository ventes;
    private final ProduitRepository produits;
    private final UserRepository utilisateurs;
    private final StockMovementService mouvements;

    public VenteService(VenteRepository ventes, ProduitRepository produits,
                        UserRepository utilisateurs, StockMovementService mouvements) {
        this.ventes = ventes;
        this.produits = produits;
        this.utilisateurs = utilisateurs;
        this.mouvements = mouvements;
    }

    @Transactional
    public Vente enregistrer(List<Long> produitIds, List<Integer> quantites, String username) {
        if (produitIds == null || produitIds.isEmpty()) {
            throw new RegleMetierException("Ajoutez au moins un produit au panier avant de valider.");
        }

        Map<Long, Integer> panier = new LinkedHashMap<>();
        for (int i = 0; i < produitIds.size(); i++) {
            Long id = produitIds.get(i);
            if (id == null) {
                continue;
            }
            Integer quantite = (quantites != null && quantites.size() > i) ? quantites.get(i) : null;
            if (quantite == null || quantite <= 0) {
                throw new RegleMetierException("La quantite doit etre superieure a 0 pour chaque produit.");
            }
            panier.merge(id, quantite, Integer::sum);
        }
        if (panier.isEmpty()) {
            throw new RegleMetierException("Ajoutez au moins un produit au panier avant de valider.");
        }

        // 1) Verification complete, sans rien modifier.
        Map<Produit, Integer> lignes = new LinkedHashMap<>();
        for (Map.Entry<Long, Integer> entree : panier.entrySet()) {
            Produit produit = produits.findById(entree.getKey())
                    .orElseThrow(() -> new RessourceIntrouvableException(
                            "Produit introuvable (id " + entree.getKey() + ")."));
            if (produit.getQuantiteStock() < entree.getValue()) {
                throw new RegleMetierException("Stock insuffisant pour « " + produit.getNom()
                        + " » : demande " + entree.getValue() + ", disponible " + produit.getQuantiteStock() + ".");
            }
            lignes.put(produit, entree.getValue());
        }

        // 2) Application : stock puis vente.
        User vendeur = utilisateurs.findByUsername(username).orElse(null);
        Vente vente = new Vente();
        vente.setDate(LocalDateTime.now());
        vente.setVendeur(vendeur);
        vente.setStatut(StatutVente.PAYEE);

        BigDecimal total = BigDecimal.ZERO;
        List<MouvementLigne> aJournaliser = new ArrayList<>();
        for (Map.Entry<Produit, Integer> entree : lignes.entrySet()) {
            Produit produit = entree.getKey();
            int quantite = entree.getValue();
            int stockAvant = produit.getQuantiteStock();
            int stockApres = stockAvant - quantite;
            produit.setQuantiteStock(stockApres);
            produits.save(produit);

            LigneVente ligne = new LigneVente(produit, quantite, produit.getPrixUnitaire());
            vente.ajouterLigne(ligne);
            total = total.add(ligne.getTotal());
            aJournaliser.add(new MouvementLigne(produit, quantite, stockAvant, stockApres));
        }
        vente.setTotal(total.setScale(2, RoundingMode.HALF_UP));

        // 3) La vente doit exister avant les mouvements (cle etrangere vente_id).
        Vente enregistree = ventes.save(vente);
        for (MouvementLigne ligne : aJournaliser) {
            mouvements.enregistrer(ligne.produit(), MovementType.SALE, ligne.quantite(),
                    ligne.stockAvant(), ligne.stockApres(),
                    "Vente #" + enregistree.getId(), enregistree);
        }
        return enregistree;
    }

    /**
     * Retour integral d'une vente : chaque ligne revient en stock et la vente
     * passe au statut RETOURNEE. Un deuxieme retour est refuse.
     */
    @Transactional
    public Vente retourner(Long id) {
        Vente vente = trouver(id);
        if (vente.getStatut() == StatutVente.RETOURNEE) {
            throw new RegleMetierException("La vente #" + id + " a deja ete retournee.");
        }
        for (LigneVente ligne : vente.getLignes()) {
            Produit produit = ligne.getProduit();
            int stockAvant = produit.getQuantiteStock();
            int stockApres = stockAvant + ligne.getQuantite();
            produit.setQuantiteStock(stockApres);
            produits.save(produit);
            mouvements.enregistrer(produit, MovementType.RETURN, ligne.getQuantite(),
                    stockAvant, stockApres, "Retour de la vente #" + vente.getId(), vente);
        }
        vente.setStatut(StatutVente.RETOURNEE);
        return ventes.save(vente);
    }

    @Transactional(readOnly = true)
    public List<Vente> listerToutes() {
        return ventes.findAllByOrderByDateDesc();
    }

    @Transactional(readOnly = true)
    public List<Vente> dernieres() {
        return ventes.findTop5ByOrderByDateDesc();
    }

    @Transactional(readOnly = true)
    public List<Vente> listerEntre(LocalDate du, LocalDate au) {
        LocalDate debut = du != null ? du : LocalDate.of(2000, 1, 1);
        LocalDate fin = au != null ? au : LocalDate.now().plusDays(1);
        return ventes.findByDateBetweenOrderByDateDesc(debut.atStartOfDay(), fin.atTime(LocalTime.MAX));
    }

    @Transactional(readOnly = true)
    public Vente trouver(Long id) {
        return ventes.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Vente introuvable (id " + id + ")."));
    }

    /** Memorise le stock avant/apres d'une ligne pour creer le mouvement ensuite. */
    private record MouvementLigne(Produit produit, int quantite, int stockAvant, int stockApres) {
    }
}
