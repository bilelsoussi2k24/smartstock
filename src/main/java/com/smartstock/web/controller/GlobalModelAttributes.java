package com.smartstock.web.controller;

import com.smartstock.entity.User;
import com.smartstock.security.CustomUserDetailsService;
import com.smartstock.web.service.ProduitService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Rend l'utilisateur connecte et le compteur d'alertes disponibles dans toutes les pages. */
@ControllerAdvice
public class GlobalModelAttributes {

    private final CustomUserDetailsService utilisateurs;
    private final ProduitService produitService;

    public GlobalModelAttributes(CustomUserDetailsService utilisateurs, ProduitService produitService) {
        this.utilisateurs = utilisateurs;
        this.produitService = produitService;
    }

    @ModelAttribute("utilisateurConnecte")
    public User utilisateurConnecte(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {
            return null;
        }
        try {
            return utilisateurs.trouver(authentication.getName());
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Nombre de produits en rupture ou sous le seuil, affiche en badge dans la navigation. */
    @ModelAttribute("nombreAlertes")
    public int nombreAlertes(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {
            return 0;
        }
        try {
            return produitService.enRupture().size() + produitService.stockFaible().size();
        } catch (RuntimeException e) {
            return 0;
        }
    }
}
