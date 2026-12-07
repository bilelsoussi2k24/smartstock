package com.smartstock.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Donnees du formulaire d'ajout / modification d'une categorie. */
public class CategorieForm {

    private Long id;

    @NotBlank(message = "Le nom de la categorie est obligatoire.")
    @Size(max = 80, message = "Le nom ne doit pas depasser 80 caracteres.")
    private String nom;

    @Size(max = 255, message = "La description ne doit pas depasser 255 caracteres.")
    private String description;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = nom;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
