package com.smartstock.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/** Produit du catalogue (table {@code products}). */
@Entity
@Table(name = "products")
public class Produit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Le nom du produit est obligatoire.")
    @Size(max = 120, message = "Le nom ne doit pas depasser 120 caracteres.")
    @Column(nullable = false, unique = true, length = 120)
    private String nom;

    @NotNull(message = "La categorie est obligatoire.")
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "categorie_id", nullable = false)
    private Categorie categorie;

    @NotNull(message = "Le prix est obligatoire.")
    @DecimalMin(value = "0.01", message = "Le prix doit etre superieur a 0.")
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal prixUnitaire = BigDecimal.ZERO;

    @Min(value = 0, message = "La quantite ne peut pas etre negative.")
    @Column(nullable = false)
    private int quantiteStock;

    @Min(value = 0, message = "Le seuil ne peut pas etre negatif.")
    @Column(nullable = false)
    private int seuilAlerte;

    /** Delai de livraison fournisseur, en jours (utilise par Smart Replenishment). */
    @Min(value = 1, message = "Le delai de livraison doit etre au moins de 1 jour.")
    @Column(name = "lead_time_days", nullable = false)
    private int leadTimeDays = 3;

    /** Nombre de jours de stock a couvrir apres la livraison. */
    @Min(value = 1, message = "La couverture doit etre au moins de 1 jour.")
    @Column(name = "coverage_days", nullable = false)
    private int coverageDays = 14;

    /** Conditionnement de commande (le fournisseur vend par lots de N unites). */
    @Min(value = 1, message = "Le conditionnement doit etre au moins de 1.")
    @Column(name = "pack_size", nullable = false)
    private int packSize = 1;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime dateCreation = LocalDateTime.now();

    public Produit() {
    }

    public Produit(String nom, Categorie categorie, BigDecimal prixUnitaire, int quantiteStock, int seuilAlerte) {
        this.nom = nom;
        this.categorie = categorie;
        this.prixUnitaire = prixUnitaire;
        this.quantiteStock = quantiteStock;
        this.seuilAlerte = seuilAlerte;
    }

    public boolean isEnAlerte() {
        return quantiteStock <= seuilAlerte;
    }

    public boolean isEnRupture() {
        return quantiteStock == 0;
    }

    public BigDecimal getValeurStock() {
        return prixUnitaire.multiply(BigDecimal.valueOf(quantiteStock)).setScale(2, RoundingMode.HALF_UP);
    }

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

    public Categorie getCategorie() {
        return categorie;
    }

    public void setCategorie(Categorie categorie) {
        this.categorie = categorie;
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

    public LocalDateTime getDateCreation() {
        return dateCreation;
    }

    public void setDateCreation(LocalDateTime dateCreation) {
        this.dateCreation = dateCreation;
    }
}
