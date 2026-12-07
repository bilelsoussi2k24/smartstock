package com.smartstock.web.controller;

import com.smartstock.entity.Categorie;
import com.smartstock.exception.RegleMetierException;
import com.smartstock.web.dto.CategorieForm;
import com.smartstock.web.service.CategorieService;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.LinkedHashMap;
import java.util.Map;

@Controller
@RequestMapping("/categories")
@PreAuthorize("hasRole('ADMIN')")
public class CategorieController {

    private final CategorieService categorieService;

    public CategorieController(CategorieService categorieService) {
        this.categorieService = categorieService;
    }

    @GetMapping
    public String liste(Model model) {
        Map<Long, Long> compteurs = new LinkedHashMap<>();
        categorieService.lister().forEach(c -> compteurs.put(c.getId(), categorieService.nombreProduits(c.getId())));
        model.addAttribute("categories", categorieService.lister());
        model.addAttribute("compteurs", compteurs);
        model.addAttribute("pageActive", "categories");
        return "categories";
    }

    @GetMapping("/nouveau")
    public String nouveau(Model model) {
        model.addAttribute("form", new CategorieForm());
        model.addAttribute("edition", false);
        model.addAttribute("pageActive", "categories");
        return "categorie-form";
    }

    @PostMapping
    public String creer(@Valid @ModelAttribute("form") CategorieForm form, BindingResult result,
                        Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            model.addAttribute("edition", false);
            model.addAttribute("pageActive", "categories");
            return "categorie-form";
        }
        try {
            categorieService.creer(form);
            redirect.addFlashAttribute("succes", "Categorie « " + form.getNom() + " » ajoutee.");
            return "redirect:/categories";
        } catch (RegleMetierException e) {
            model.addAttribute("erreur", e.getMessage());
            model.addAttribute("edition", false);
            model.addAttribute("pageActive", "categories");
            return "categorie-form";
        }
    }

    @GetMapping("/{id}/modifier")
    public String editer(@PathVariable Long id, Model model) {
        Categorie categorie = categorieService.trouver(id);
        CategorieForm form = new CategorieForm();
        form.setId(categorie.getId());
        form.setNom(categorie.getNom());
        form.setDescription(categorie.getDescription());
        model.addAttribute("form", form);
        model.addAttribute("edition", true);
        model.addAttribute("pageActive", "categories");
        return "categorie-form";
    }

    @PostMapping("/{id}")
    public String modifier(@PathVariable Long id, @Valid @ModelAttribute("form") CategorieForm form,
                           BindingResult result, Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            model.addAttribute("edition", true);
            model.addAttribute("pageActive", "categories");
            return "categorie-form";
        }
        try {
            categorieService.modifier(id, form);
            redirect.addFlashAttribute("succes", "Categorie « " + form.getNom() + " » mise a jour.");
            return "redirect:/categories";
        } catch (RegleMetierException e) {
            model.addAttribute("erreur", e.getMessage());
            model.addAttribute("edition", true);
            model.addAttribute("pageActive", "categories");
            return "categorie-form";
        }
    }

    @PostMapping("/{id}/supprimer")
    public String supprimer(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            categorieService.supprimer(id);
            redirect.addFlashAttribute("succes", "Categorie supprimee.");
        } catch (RegleMetierException e) {
            redirect.addFlashAttribute("erreur", e.getMessage());
        }
        return "redirect:/categories";
    }
}
