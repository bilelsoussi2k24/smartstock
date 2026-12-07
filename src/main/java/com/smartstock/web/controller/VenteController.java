package com.smartstock.web.controller;

import com.smartstock.entity.Produit;
import com.smartstock.entity.Vente;
import com.smartstock.exception.RegleMetierException;
import com.smartstock.web.service.CategorieService;
import com.smartstock.web.service.ProduitService;
import com.smartstock.web.service.VenteService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/ventes")
public class VenteController {

    private final VenteService venteService;
    private final ProduitService produitService;
    private final CategorieService categorieService;

    public VenteController(VenteService venteService, ProduitService produitService,
                           CategorieService categorieService) {
        this.venteService = venteService;
        this.produitService = produitService;
        this.categorieService = categorieService;
    }

    @GetMapping
    public String nouvelleVente(Model model) {
        List<Produit> disponibles = produitService.rechercher(null, null, "nom").stream()
                .filter(p -> p.getQuantiteStock() > 0)
                .toList();
        model.addAttribute("produits", disponibles);
        model.addAttribute("categories", categorieService.lister());
        model.addAttribute("pageActive", "ventes");
        return "sales";
    }

    @PostMapping
    public String enregistrer(@RequestParam(name = "produitId", required = false) List<Long> produitIds,
                              @RequestParam(name = "quantite", required = false) List<Integer> quantites,
                              Authentication authentication, RedirectAttributes redirect) {
        try {
            Vente vente = venteService.enregistrer(produitIds, quantites, authentication.getName());
            redirect.addFlashAttribute("succes", "Vente n° " + vente.getId()
                    + " enregistree : " + vente.getTotal() + " DT.");
            return "redirect:/ventes/" + vente.getId();
        } catch (RegleMetierException e) {
            redirect.addFlashAttribute("erreur", e.getMessage());
            return "redirect:/ventes";
        }
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        Vente vente = venteService.trouver(id);
        model.addAttribute("vente", vente);
        model.addAttribute("pageActive", "ventes");
        return "sale-detail";
    }

    /** Retour integral d'une vente : les articles reviennent en stock (ADMIN). */
    @PostMapping("/{id}/retour")
    @PreAuthorize("hasRole('ADMIN')")
    public String retourner(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            Vente vente = venteService.retourner(id);
            redirect.addFlashAttribute("succes", "Vente #" + vente.getId()
                    + " retournee : les articles sont revenus en stock.");
        } catch (RegleMetierException e) {
            redirect.addFlashAttribute("erreur", e.getMessage());
        }
        return "redirect:/ventes/" + id;
    }
}
