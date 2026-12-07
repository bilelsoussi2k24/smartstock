package com.smartstock.web.controller;

import com.smartstock.exception.RessourceIntrouvableException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Transforme les erreurs metier en page lisible au lieu d'une trace technique. */
@ControllerAdvice
public class ErreurController {

    private static final Logger log = LoggerFactory.getLogger(ErreurController.class);

    @ExceptionHandler(RessourceIntrouvableException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String introuvable(RessourceIntrouvableException e, Model model, HttpServletRequest request) {
        model.addAttribute("statut", 404);
        model.addAttribute("titre", "Element introuvable");
        model.addAttribute("message", e.getMessage());
        model.addAttribute("chemin", request.getRequestURI());
        return "error";
    }

    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public String interdit(AccessDeniedException e, Model model, HttpServletRequest request) {
        model.addAttribute("statut", 403);
        model.addAttribute("titre", "Acces refuse");
        model.addAttribute("message", "Votre compte n'a pas les droits necessaires pour cette page.");
        model.addAttribute("chemin", request.getRequestURI());
        return "error";
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public String erreur(Exception e, Model model, HttpServletRequest request) {
        log.error("Erreur sur {} : {}", request.getRequestURI(), e.toString(), e);
        model.addAttribute("statut", 500);
        model.addAttribute("titre", "Une erreur est survenue");
        model.addAttribute("message", e.getMessage() == null ? "Erreur interne" : e.getMessage());
        model.addAttribute("chemin", request.getRequestURI());
        return "error";
    }
}
