package com.smartstock.web.controller;

import com.smartstock.web.dto.PointJour;
import com.smartstock.web.service.ProduitService;
import com.smartstock.web.service.StatistiqueService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Controller
public class StatistiqueController {

    private final StatistiqueService statistiqueService;
    private final ProduitService produitService;

    public StatistiqueController(StatistiqueService statistiqueService, ProduitService produitService) {
        this.statistiqueService = statistiqueService;
        this.produitService = produitService;
    }

    @GetMapping("/statistiques")
    public String statistiques(Model model) {
        List<PointJour> serie = statistiqueService.chiffreAffairesParJour(30);
        Map<String, java.math.BigDecimal> parCategorie = statistiqueService.chiffreAffairesParCategorie();
        model.addAttribute("chiffreAffaires", statistiqueService.chiffreAffaires());
        model.addAttribute("nombreVentes", statistiqueService.nombreVentes());
        model.addAttribute("quantiteVendue", statistiqueService.quantiteVendue());
        model.addAttribute("panierMoyen", statistiqueService.panierMoyen());
        model.addAttribute("valeurStock", produitService.valeurStock());
        model.addAttribute("topProduits", statistiqueService.produitsLesPlusVendus(10));
        model.addAttribute("labels", serie.stream()
                .map(p -> p.jour().format(DateTimeFormatter.ofPattern("dd/MM")))
                .toList());
        model.addAttribute("valeurs", serie.stream().map(PointJour::montant).toList());
        model.addAttribute("categoriesLabels", parCategorie.keySet());
        model.addAttribute("categoriesValeurs", parCategorie.values());
        model.addAttribute("pageActive", "statistiques");
        return "statistics";
    }
}
