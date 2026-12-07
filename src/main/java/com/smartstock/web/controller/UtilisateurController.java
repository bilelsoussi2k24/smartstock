package com.smartstock.web.controller;

import com.smartstock.entity.Role;
import com.smartstock.exception.RegleMetierException;
import com.smartstock.web.service.UtilisateurService;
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

/** Gestion des comptes (ADMIN uniquement). */
@Controller
@RequestMapping("/utilisateurs")
@PreAuthorize("hasRole('ADMIN')")
public class UtilisateurController {

    private final UtilisateurService utilisateurService;

    public UtilisateurController(UtilisateurService utilisateurService) {
        this.utilisateurService = utilisateurService;
    }

    @GetMapping
    public String liste(Model model) {
        model.addAttribute("utilisateurs", utilisateurService.lister());
        model.addAttribute("roles", Role.values());
        model.addAttribute("nombreAdmins", utilisateurService.compterAdministrateurs());
        model.addAttribute("pageActive", "utilisateurs");
        return "users";
    }

    @PostMapping
    public String creer(@RequestParam String username,
                        @RequestParam String fullName,
                        @RequestParam String password,
                        @RequestParam(defaultValue = "EMPLOYEE") Role role,
                        RedirectAttributes redirect) {
        try {
            utilisateurService.creer(username, fullName, password, role);
            redirect.addFlashAttribute("succes", "Compte « " + username.trim().toLowerCase() + " » cree.");
        } catch (RegleMetierException e) {
            redirect.addFlashAttribute("erreur", e.getMessage());
        }
        return "redirect:/utilisateurs";
    }

    @PostMapping("/{id}/role")
    public String changerRole(@PathVariable Long id, @RequestParam Role role, RedirectAttributes redirect) {
        try {
            utilisateurService.changerRole(id, role);
            redirect.addFlashAttribute("succes", "Role mis a jour.");
        } catch (RegleMetierException e) {
            redirect.addFlashAttribute("erreur", e.getMessage());
        }
        return "redirect:/utilisateurs";
    }

    @PostMapping("/{id}/mot-de-passe")
    public String reinitialiser(@PathVariable Long id, @RequestParam String password,
                                RedirectAttributes redirect) {
        try {
            utilisateurService.reinitialiserMotDePasse(id, password);
            redirect.addFlashAttribute("succes", "Mot de passe reinitialise.");
        } catch (RegleMetierException e) {
            redirect.addFlashAttribute("erreur", e.getMessage());
        }
        return "redirect:/utilisateurs";
    }

    @PostMapping("/{id}/activation")
    public String activer(@PathVariable Long id, Authentication authentication, RedirectAttributes redirect) {
        try {
            var utilisateur = utilisateurService.basculerActivation(id, authentication.getName());
            redirect.addFlashAttribute("succes", "Compte « " + utilisateur.getUsername() + " » "
                    + (utilisateur.isEnabled() ? "active." : "desactive."));
        } catch (RegleMetierException e) {
            redirect.addFlashAttribute("erreur", e.getMessage());
        }
        return "redirect:/utilisateurs";
    }
}
