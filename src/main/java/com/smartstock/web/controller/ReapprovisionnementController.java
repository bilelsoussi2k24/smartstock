package com.smartstock.web.controller;

import com.smartstock.entity.PrioriteReappro;
import com.smartstock.exception.RegleMetierException;
import com.smartstock.web.dto.SuggestionReappro;
import com.smartstock.web.service.AppSettingsService;
import com.smartstock.web.service.CategorieService;
import com.smartstock.web.service.ProduitService;
import com.smartstock.web.service.ReapprovisionnementService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Smart Replenishment : recommandations calculees a partir des ventes reelles. */
@Controller
@RequestMapping("/reapprovisionnement")
@PreAuthorize("hasRole('ADMIN')")
public class ReapprovisionnementController {

    private final ReapprovisionnementService moteur;
    private final ProduitService produitService;
    private final CategorieService categorieService;
    private final AppSettingsService settingsService;

    public ReapprovisionnementController(ReapprovisionnementService moteur, ProduitService produitService,
                                         CategorieService categorieService, AppSettingsService settingsService) {
        this.moteur = moteur;
        this.produitService = produitService;
        this.categorieService = categorieService;
        this.settingsService = settingsService;
    }

    @GetMapping
    public String page(@RequestParam(required = false) String priorite,
                       @RequestParam(required = false) Long categorie,
                       Model model) {
        PrioriteReappro prioriteFiltre = convertirPriorite(priorite);
        List<SuggestionReappro> suggestions = moteur.suggestions(prioriteFiltre, categorie);
        List<SuggestionReappro> toutes = moteur.suggestions();

        // Cles textuelles : Thymeleaf/SpEL ne convertit pas une chaine en cle d'enum.
        Map<String, Long> repartition = new LinkedHashMap<>();
        for (PrioriteReappro p : PrioriteReappro.values()) {
            repartition.put(p.name(), toutes.stream().filter(s -> s.priorite() == p).count());
        }

        int quantiteTotale = toutes.stream().mapToInt(SuggestionReappro::quantiteRecommandee).sum();
        BigDecimal valeurTotale = toutes.stream()
                .map(SuggestionReappro::valeurEstimee)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        model.addAttribute("suggestions", suggestions);
        model.addAttribute("repartition", repartition);
        model.addAttribute("priorites", PrioriteReappro.values());
        model.addAttribute("prioriteFiltre", prioriteFiltre);
        model.addAttribute("categories", categorieService.lister());
        model.addAttribute("categorieFiltre", categorie);
        model.addAttribute("parametres", settingsService.parametres());
        model.addAttribute("quantiteTotale", quantiteTotale);
        model.addAttribute("valeurTotale", valeurTotale);
        model.addAttribute("nombreCommandes", toutes.stream().filter(SuggestionReappro::isCommandeUtile).count());
        model.addAttribute("pageActive", "reapprovisionnement");
        return "replenishment";
    }

    /** Reception d'une commande recommandee : cree une entree de stock tracee. */
    @PostMapping("/{produitId}/commander")
    public String commander(@PathVariable Long produitId,
                            @RequestParam(defaultValue = "0") int quantite,
                            RedirectAttributes redirect) {
        try {
            var produit = produitService.entreeStock(produitId, quantite,
                    "Reception d'une commande recommandee par Smart Replenishment");
            redirect.addFlashAttribute("succes", "Commande receptionnee : +" + quantite
                    + " u de « " + produit.getNom() + " » (stock : " + produit.getQuantiteStock() + ").");
        } catch (RegleMetierException e) {
            redirect.addFlashAttribute("erreur", e.getMessage());
        }
        return "redirect:/reapprovisionnement";
    }

    private PrioriteReappro convertirPriorite(String priorite) {
        if (priorite == null || priorite.isBlank()) {
            return null;
        }
        try {
            return PrioriteReappro.valueOf(priorite);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
