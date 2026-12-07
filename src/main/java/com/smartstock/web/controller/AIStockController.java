package com.smartstock.web.controller;

import com.smartstock.web.dto.AIStockRequest;
import com.smartstock.web.dto.AIStockResponse;
import com.smartstock.web.service.AIStockAssistantService;
import com.smartstock.web.service.ai.AIStockNarrativeProvider;
import jakarta.validation.Valid;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.util.Map;

/**
 * Assistant IA de gestion de stock, reserve au role ADMIN.
 *
 * <p>La page est en lecture seule : l'assistant ne peut ni modifier le stock,
 * ni creer de vente ou de commande. Les questions sont des donnees, jamais du
 * SQL : elles sont classees par mots-cles et les reponses viennent des services.</p>
 */
@Controller
@RequestMapping("/assistant")
@PreAuthorize("hasRole('ADMIN')")
public class AIStockController {

    private final AIStockAssistantService assistant;
    private final AIStockNarrativeProvider narrateur;

    public AIStockController(AIStockAssistantService assistant, AIStockNarrativeProvider narrateur) {
        this.assistant = assistant;
        this.narrateur = narrateur;
    }

    @GetMapping
    public String page(Model model) {
        model.addAttribute("suggestions", AIStockAssistantService.SUGGESTIONS);
        model.addAttribute("iaConfiguree", narrateur.estConfigure());
        model.addAttribute("modeleIa", narrateur.nomModele());
        return "assistant";
    }

    @PostMapping("/api/ask")
    @ResponseBody
    public AIStockResponse demander(@Valid @RequestBody AIStockRequest requete) {
        return assistant.repondre(requete.question());
    }

    /** Question vide ou trop longue : erreur 400 en JSON, pas une page d'erreur. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ResponseBody
    public Map<String, String> questionInvalide(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(DefaultMessageSourceResolvable::getDefaultMessage)
                .orElse("Question invalide.");
        return Map.of("erreur", message);
    }
}
