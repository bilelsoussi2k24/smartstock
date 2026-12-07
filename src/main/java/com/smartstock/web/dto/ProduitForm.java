package com.smartstock.web.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Donnees du formulaire d'ajout / modification d'un produit. */
public class ProduitForm {

    private Long id;

    @NotBlank(message = "Le nom du produit est obligatoire.")
    @Size(max = 120, message = "Le nom ne doit pas depasser 120 caracteres.")
    private String nom;

    @NotNull(message = "Choisissez une categorie.")
    private Long categorieId;

    @NotNull(message = "Le prix est obligatoire.")
    @DecimalMin(value = "0.01", message = "Le prix doit etre superieur a 0.")
    private BigDecimal prixUnitaire;

    @Min(value = 0, message = "La quantite ne peut pas etre negative.")
    private int quantiteStock;

    @Min(value = 0, message = "Le seuil ne peut pas etre negatif.")
    private int seuilAlerte;

    @Min(value = 1, message = "Le delai de livraison doit etre au moins de 1 jour.")
    private int leadTimeDays = 3;

    @Min(value = 1, message = "La couverture doit etre au moins de 1 jour.")
    private int coverageDays = 14;

    @Min(value = 1, message = "Le conditionnement doit etre au moins de 1.")
    private int packSize = 1;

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

    public Long getCategorieId() {
        return categorieId;
    }

    public void setCategorieId(Long categorieId) {
        this.categorieId = categorieId;
    }

    public BigDecimal getPrixUnitaire() {
        return prixUnitaire;
    }

    public void setPrixUnitaire(BigDecimal prixUnitaire) {
        this.prixUnitaire = prixUnitaire;
    }

    public int getQuantiteStock() {
        return quantiteStock;
    }

    public void setQuantiteStock(int quantiteStock) {
        this.quantiteStock = quantiteStock;
    }

    public int getSeuilAlerte() {
        return seuilAlerte;
    }

    public void setSeuilAlerte(int seuilAlerte) {
        this.seuilAlerte = seuilAlerte;
    }

    public int getLeadTimeDays() {
        return leadTimeDays;
    }

    public void setLeadTimeDays(int leadTimeDays) {
        this.leadTimeDays = leadTimeDays;
    }

    public int getCoverageDays() {
        return coverageDays;
    }

    public void setCoverageDays(int coverageDays) {
        this.coverageDays = coverageDays;
    }

    public int getPackSize() {
        return packSize;
    }

    public void setPackSize(int packSize) {
        this.packSize = packSize;
    }
}
