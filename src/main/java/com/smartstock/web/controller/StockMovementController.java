package com.smartstock.web.controller;

import com.smartstock.entity.MovementType;
import com.smartstock.web.service.ProduitService;
import com.smartstock.web.service.StockMovementService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

/** Journal complet des mouvements de stock (reserve aux administrateurs). */
@Controller
@RequestMapping("/mouvements")
@PreAuthorize("hasRole('ADMIN')")
public class StockMovementController {

    private static final int TAILLE_PAGE = 20;

    private final StockMovementService mouvementService;
    private final ProduitService produitService;

    public StockMovementController(StockMovementService mouvementService, ProduitService produitService) {
        this.mouvementService = mouvementService;
        this.produitService = produitService;
    }

    @GetMapping
    public String journal(@RequestParam(required = false) Long produit,
                          @RequestParam(required = false) String type,
                          @RequestParam(required = false)
                          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
                          @RequestParam(required = false)
                          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
                          @RequestParam(defaultValue = "0") int page,
                          Model model) {
        if (du != null && au != null && du.isAfter(au)) {
            LocalDate tampon = du;
            du = au;
            au = tampon;
        }
        MovementType typeSelectionne = convertirType(type);

        StockMovementService.JournalMouvements journal =
                mouvementService.rechercher(produit, typeSelectionne, du, au, page, TAILLE_PAGE);

        int nombrePages = Math.max(1, journal.page().getTotalPages());
        List<Integer> pages = IntStream.range(0, nombrePages).boxed().toList();

        model.addAttribute("journal", journal);
        model.addAttribute("mouvements", journal.page().getContent());
        model.addAttribute("pages", pages);
        model.addAttribute("pageCourante", journal.page().getNumber());
        model.addAttribute("totalPages", nombrePages);
        model.addAttribute("totalMouvements", journal.page().getTotalElements());
        model.addAttribute("totalEntrees", journal.totalEntrees());
        model.addAttribute("totalSorties", journal.totalSorties());
        model.addAttribute("produits", produitService.lister());
        model.addAttribute("types", MovementType.values());
        model.addAttribute("produitSelectionne", produit);
        model.addAttribute("typeSelectionne", typeSelectionne);
        model.addAttribute("du", du);
        model.addAttribute("au", au);
        model.addAttribute("pageActive", "mouvements");
        return "movements";
    }

    private MovementType convertirType(String type) {
        if (type == null || type.isBlank()) {
            return null;
        }
        try {
            return MovementType.valueOf(type);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
