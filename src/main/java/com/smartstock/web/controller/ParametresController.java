package com.smartstock.web.controller;

import com.smartstock.web.service.AppSettingsService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;

/** Parametres globaux du moteur de reapprovisionnement. */
@Controller
@RequestMapping("/parametres")
@PreAuthorize("hasRole('ADMIN')")
public class ParametresController {

    private final AppSettingsService settingsService;

    public ParametresController(AppSettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @GetMapping
    public String page(Model model) {
        model.addAttribute("parametres", settingsService.parametres());
        model.addAttribute("pageActive", "parametres");
        return "settings";
    }

    @PostMapping
    public String enregistrer(@RequestParam int analysisDays,
                              @RequestParam BigDecimal serviceLevelZ,
                              @RequestParam int defaultLeadTimeDays,
                              @RequestParam int defaultCoverageDays,
                              RedirectAttributes redirect) {
        try {
            settingsService.enregistrer(analysisDays, serviceLevelZ, defaultLeadTimeDays, defaultCoverageDays);
            redirect.addFlashAttribute("succes", "Parametres du moteur enregistres.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("erreur", e.getMessage());
        }
        return "redirect:/parametres";
    }
}
