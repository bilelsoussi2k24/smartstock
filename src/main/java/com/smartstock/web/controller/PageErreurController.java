package com.smartstock.web.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Page affichee quand un employe tente d'ouvrir une page reservee a l'administrateur. */
@Controller
public class PageErreurController {

    @GetMapping("/acces-refuse")
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public String accesRefuse(Model model, HttpServletRequest request) {
        model.addAttribute("statut", 403);
        model.addAttribute("titre", "Acces refuse");
        model.addAttribute("message", "Cette page est reservee a l'administrateur.");
        model.addAttribute("chemin", request.getRequestURI());
        return "error";
    }
}
