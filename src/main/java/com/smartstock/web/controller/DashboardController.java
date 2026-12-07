package com.smartstock.web.controller;

import com.smartstock.web.dto.PointJour;
import com.smartstock.web.service.ProduitService;
import com.smartstock.web.service.StatistiqueService;
import com.smartstock.web.service.VenteService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.format.DateTimeFormatter;
import java.util.List;

@Controller
public class DashboardController {

    private final ProduitService produitService;
    private final VenteService venteService;
    private final StatistiqueService statistiqueService;

    public DashboardController(ProduitService produitService, VenteService venteService,
                               StatistiqueService statistiqueService) {
        this.produitService = produitService;
        this.venteService = venteService;
        this.statistiqueService = statistiqueService;
    }

    @GetMapping({"/", "/dashboard"})
    public String dashboard(Model model) {
        List<PointJour> serie = statistiqueService.chiffreAffairesParJour(7);
        model.addAttribute("nombreProduits", produitService.compter());
        model.addAttribute("nombreVentes", statistiqueService.nombreVentes());
        model.addAttribute("chiffreAffaires", statistiqueService.chiffreAffaires());
        model.addAttribute("valeurStock", statistiqueService.valeurStock());
        model.addAttribute("ruptures", produitService.enRupture());
        model.addAttribute("stockFaible", produitService.stockFaible());
        model.addAttribute("topProduits", statistiqueService.produitsLesPlusVendus(5));
        model.addAttribute("dernieresVentes", venteService.dernieres());
        model.addAttribute("labels", serie.stream()
                .map(p -> p.jour().format(DateTimeFormatter.ofPattern("dd/MM")))
                .toList());
        model.addAttribute("valeurs", serie.stream().map(PointJour::montant).toList());
        model.addAttribute("pageActive", "dashboard");
        return "dashboard";
    }
}
