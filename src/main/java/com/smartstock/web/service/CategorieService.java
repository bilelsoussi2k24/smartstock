package com.smartstock.web.service;

import com.smartstock.entity.Categorie;
import com.smartstock.exception.RegleMetierException;
import com.smartstock.exception.RessourceIntrouvableException;
import com.smartstock.repository.CategorieRepository;
import com.smartstock.repository.ProduitRepository;
import com.smartstock.web.dto.CategorieForm;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class CategorieService {

    private final CategorieRepository categories;
    private final ProduitRepository produits;

    public CategorieService(CategorieRepository categories, ProduitRepository produits) {
        this.categories = categories;
        this.produits = produits;
    }

    public List<Categorie> lister() {
        return categories.findAllByOrderByNomAsc();
    }

    public Categorie trouver(Long id) {
        return categories.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Categorie introuvable (id " + id + ")."));
    }

    @Transactional
    public Categorie creer(CategorieForm form) {
        verifierNomLibre(form.getNom(), null);
        Categorie categorie = new Categorie(form.getNom().trim(), form.getDescription());
        return categories.save(categorie);
    }

    @Transactional
    public Categorie modifier(Long id, CategorieForm form) {
        Categorie categorie = trouver(id);
        verifierNomLibre(form.getNom(), id);
        categorie.setNom(form.getNom().trim());
        categorie.setDescription(form.getDescription());
        return categories.save(categorie);
    }

    @Transactional
    public void supprimer(Long id) {
        Categorie categorie = trouver(id);
        long utilisee = produits.countByCategorieId(id);
        if (utilisee > 0) {
            throw new RegleMetierException("Suppression impossible : " + utilisee
                    + " produit(s) utilisent la categorie « " + categorie.getNom() + " ».");
        }
        categories.delete(categorie);
    }

    public long nombreProduits(Long categorieId) {
        return produits.countByCategorieId(categorieId);
    }

    private void verifierNomLibre(String nom, Long idIgnore) {
        categories.findByNomIgnoreCase(nom.trim()).ifPresent(autre -> {
            if (idIgnore == null || !autre.getId().equals(idIgnore)) {
                throw new RegleMetierException("Une categorie nommee « " + nom.trim() + " » existe deja.");
            }
        });
    }
}
