package com.smartstock.web.service;

import com.smartstock.entity.MovementType;
import com.smartstock.entity.Produit;
import com.smartstock.entity.StockMovement;
import com.smartstock.entity.User;
import com.smartstock.entity.Vente;
import com.smartstock.exception.RegleMetierException;
import com.smartstock.repository.StockMovementRepository;
import com.smartstock.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Journal des mouvements de stock.
 *
 * <p>Point central de la tracabilite : chaque service metier (vente, entree,
 * ajustement, retour) passe par {@link #enregistrer} pour laisser une trace.
 * La methode verifie que le mouvement est coherent ({@code avant + variation = apres})
 * et refuse toute quantite negative : le stock ne peut donc jamais descendre
 * sous zero par un mouvement mal calcule.</p>
 *
 * <p>Le filtrage est fait en Java : le volume d'un petit commerce reste faible
 * et cela evite des requetes JPQL conditionnelles difficiles a lire. La
 * pagination est ensuite construite avec {@link PageImpl}.</p>
 */
@Service
public class StockMovementService {

    private final StockMovementRepository mouvements;
    private final UserRepository utilisateurs;

    public StockMovementService(StockMovementRepository mouvements, UserRepository utilisateurs) {
        this.mouvements = mouvements;
        this.utilisateurs = utilisateurs;
    }

    /**
     * Enregistre un mouvement coherent. A appeler dans la transaction metier
     * (vente, entree, ajustement...) pour que tout soit annule ensemble en cas d'erreur.
     */
    @Transactional
    public StockMovement enregistrer(Produit produit, MovementType type, int quantite,
                                     int quantiteAvant, int quantiteApres,
                                     String motif, Vente vente) {
        if (produit == null || type == null) {
            throw new RegleMetierException("Un mouvement doit avoir un produit et un type.");
        }
        if (quantite < 0) {
            throw new RegleMetierException("La quantite d'un mouvement ne peut pas etre negative.");
        }
        if (quantiteAvant < 0 || quantiteApres < 0) {
            throw new RegleMetierException("Le stock ne peut pas devenir negatif.");
        }
        int variation = type.isEntree() ? quantite : -quantite;
        if (quantiteAvant + variation != quantiteApres) {
            throw new RegleMetierException("Mouvement incoherent : " + quantiteAvant
                    + (variation >= 0 ? " + " : " - ") + Math.abs(variation)
                    + " ne donne pas " + quantiteApres + ".");
        }
        StockMovement mouvement = new StockMovement(produit, type, quantite, quantiteAvant,
                quantiteApres, motif, utilisateurCourant(), vente);
        return mouvements.save(mouvement);
    }

    /**
     * Retrouve l'utilisateur connecte depuis Spring Security.
     * Retourne {@code null} hors requete HTTP (tests, initialisation).
     */
    private User utilisateurCourant() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return utilisateurs.findByUsername(auth.getName()).orElse(null);
    }

    @Transactional(readOnly = true)
    public List<StockMovement> lister() {
        return mouvements.findAllByOrderByDateDescIdDesc();
    }

    @Transactional(readOnly = true)
    public List<StockMovement> listerPourProduit(Long produitId) {
        return mouvements.findByProduitIdOrderByDateDescIdDesc(produitId);
    }

    @Transactional(readOnly = true)
    public long compterPourProduit(Long produitId) {
        return mouvements.countByProduitId(produitId);
    }

    /**
     * Journal filtre + pagine.
     *
     * @param produitId produit precis (null = tous)
     * @param type      type de mouvement (null = tous)
     * @param du        date de debut incluse (null = pas de borne)
     * @param au        date de fin incluse (null = pas de borne)
     */
    @Transactional(readOnly = true)
    public JournalMouvements rechercher(Long produitId, MovementType type,
                                        LocalDate du, LocalDate au,
                                        int page, int taille) {
        List<StockMovement> filtres = new ArrayList<>();
        LocalDateTime debut = du != null ? du.atStartOfDay() : null;
        LocalDateTime fin = au != null ? au.atTime(LocalTime.MAX) : null;

        for (StockMovement m : mouvements.findAllByOrderByDateDescIdDesc()) {
            if (produitId != null && !produitId.equals(m.getProduit().getId())) {
                continue;
            }
            if (type != null && m.getType() != type) {
                continue;
            }
            if (debut != null && m.getDate().isBefore(debut)) {
                continue;
            }
            if (fin != null && m.getDate().isAfter(fin)) {
                continue;
            }
            filtres.add(m);
        }

        int totalEntrees = filtres.stream().filter(m -> m.getType().isEntree())
                .mapToInt(StockMovement::getQuantite).sum();
        int totalSorties = filtres.stream().filter(m -> !m.getType().isEntree())
                .mapToInt(StockMovement::getQuantite).sum();

        int taillePage = Math.max(1, taille);
        int index = Math.max(0, page);
        int debutPage = Math.min(index * taillePage, filtres.size());
        int finPage = Math.min(debutPage + taillePage, filtres.size());
        Page<StockMovement> resultat = new PageImpl<>(
                filtres.subList(debutPage, finPage),
                PageRequest.of(index, taillePage),
                filtres.size());

        return new JournalMouvements(resultat, totalEntrees, totalSorties);
    }

    /** Resultat du journal : la page demandee + les totaux de la selection. */
    public record JournalMouvements(Page<StockMovement> page, int totalEntrees, int totalSorties) {

        public int getTotalMouvements() {
            return (int) page.getTotalElements();
        }

        public String getLibellePeriode(LocalDate du, LocalDate au) {
            if (du == null && au == null) {
                return "tous les mouvements";
            }
            String debut = du != null ? du.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy",
                    Locale.FRENCH)) : "origine";
            String fin = au != null ? au.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy",
                    Locale.FRENCH)) : "aujourd'hui";
            return "du " + debut + " au " + fin;
        }
    }
}
