package com.smartstock.web.controller;

import com.smartstock.entity.StatutVente;
import com.smartstock.entity.Vente;
import com.smartstock.web.service.VenteService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Controller
public class HistoriqueController {

    private final VenteService venteService;

    public HistoriqueController(VenteService venteService) {
        this.venteService = venteService;
    }

    @GetMapping("/historique")
    public String historique(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
            Model model) {
        List<Vente> ventes = (du != null || au != null) ? venteService.listerEntre(du, au) : venteService.listerToutes();
        // Seules les ventes payees comptent dans le montant : un retour annule la vente.
        BigDecimal total = ventes.stream()
                .filter(v -> v.getStatut() == StatutVente.PAYEE)
                .map(Vente::getTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        model.addAttribute("ventes", ventes);
        model.addAttribute("du", du);
        model.addAttribute("au", au);
        model.addAttribute("totalFiltre", total);
        model.addAttribute("pageActive", "historique");
        return "history";
    }
}
