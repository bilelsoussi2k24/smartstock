package com.smartstock.web.controller;

import com.smartstock.entity.Produit;
import com.smartstock.exception.RegleMetierException;
import com.smartstock.web.dto.ProduitForm;
import com.smartstock.web.service.AppSettingsService;
import com.smartstock.web.service.CategorieService;
import com.smartstock.web.service.ProduitService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/produits")
public class ProduitController {

    private final ProduitService produitService;
    private final CategorieService categorieService;
    private final AppSettingsService settingsService;

    public ProduitController(ProduitService produitService, CategorieService categorieService,
                             AppSettingsService settingsService) {
        this.produitService = produitService;
        this.categorieService = categorieService;
        this.settingsService = settingsService;
    }

    @GetMapping
    public String liste(@RequestParam(required = false) String q,
                        @RequestParam(required = false) Long categorie,
                        @RequestParam(defaultValue = "nom") String tri,
                        Model model) {
        List<Produit> produits = produitService.rechercher(q, categorie, tri);
        model.addAttribute("produits", produits);
        model.addAttribute("categories", categorieService.lister());
        model.addAttribute("q", q);
        model.addAttribute("categorieSelectionnee", categorie);
        model.addAttribute("tri", tri);
        model.addAttribute("valeurTotale", produits.stream()
                .map(Produit::getValeurStock)
                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add));
        model.addAttribute("pageActive", "produits");
        return "products";
    }

    @GetMapping("/nouveau")
    @PreAuthorize("hasRole('ADMIN')")
    public String nouveau(Model model) {
        ProduitForm form = new ProduitForm();
        var parametres = settingsService.parametres();
        form.setLeadTimeDays(parametres.getDefaultLeadTimeDays());
        form.setCoverageDays(parametres.getDefaultCoverageDays());
        model.addAttribute("form", form);
        preparerFormulaire(model, false, null);
        return "product-form";
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public String creer(@Valid @ModelAttribute("form") ProduitForm form, BindingResult result,
                        Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            preparerFormulaire(model, false, null);
            return "product-form";
        }
        try {
            produitService.ajouter(form);
            redirect.addFlashAttribute("succes", "Produit « " + form.getNom() + " » ajoute.");
            return "redirect:/produits";
        } catch (RegleMetierException e) {
            preparerFormulaire(model, false, e.getMessage());
            return "product-form";
        }
    }

    @GetMapping("/{id}/modifier")
    @PreAuthorize("hasRole('ADMIN')")
    public String editer(@PathVariable Long id, Model model) {
        model.addAttribute("form", produitService.versFormulaire(id));
        preparerFormulaire(model, true, null);
        return "product-form";
    }

    @PostMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public String modifier(@PathVariable Long id, @Valid @ModelAttribute("form") ProduitForm form,
                           BindingResult result, Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            preparerFormulaire(model, true, null);
            return "product-form";
        }
        try {
            produitService.modifier(id, form);
            redirect.addFlashAttribute("succes", "Produit « " + form.getNom() + " » mis a jour.");
            return "redirect:/produits";
        } catch (RegleMetierException e) {
            preparerFormulaire(model, true, e.getMessage());
            return "product-form";
        }
    }

    /** Entree de marchandise : le stock augmente et un mouvement PURCHASE est journalise. */
    @PostMapping("/{id}/entree")
    @PreAuthorize("hasRole('ADMIN')")
    public String entreeStock(@PathVariable Long id,
                              @RequestParam(defaultValue = "0") int quantite,
                              @RequestParam(required = false) String motif,
                              RedirectAttributes redirect) {
        try {
            Produit produit = produitService.entreeStock(id, quantite, motif);
            redirect.addFlashAttribute("succes", "Entree enregistree : +" + quantite
                    + " u de « " + produit.getNom() + " » (stock : " + produit.getQuantiteStock() + ").");
        } catch (RegleMetierException e) {
            redirect.addFlashAttribute("erreur", e.getMessage());
        }
        return "redirect:/produits";
    }

    @PostMapping("/{id}/supprimer")
    @PreAuthorize("hasRole('ADMIN')")
    public String supprimer(@PathVariable Long id, RedirectAttributes redirect) {
        Produit produit = produitService.trouver(id);
        try {
            produitService.supprimer(id);
            redirect.addFlashAttribute("succes", "Produit « " + produit.getNom() + " » supprime.");
        } catch (RegleMetierException e) {
            redirect.addFlashAttribute("erreur", e.getMessage());
        }
        return "redirect:/produits";
    }

    private void preparerFormulaire(Model model, boolean edition, String erreur) {
        model.addAttribute("categories", categorieService.lister());
        model.addAttribute("edition", edition);
        model.addAttribute("pageActive", edition ? "produits" : "produits");
        if (erreur != null) {
            model.addAttribute("erreur", erreur);
        }
    }
}
