package com.smartstock.web.controller;

import com.smartstock.web.service.ProduitService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AlerteController {

    private final ProduitService produitService;

    public AlerteController(ProduitService produitService) {
        this.produitService = produitService;
    }

    @GetMapping("/alertes")
    public String alertes(Model model) {
        model.addAttribute("ruptures", produitService.enRupture());
        model.addAttribute("stocksFaibles", produitService.stockFaible());
        model.addAttribute("pageActive", "alertes");
        return "alerts";
    }
}
