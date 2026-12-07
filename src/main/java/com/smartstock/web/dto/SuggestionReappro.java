package com.smartstock.web.dto;

import com.smartstock.entity.PrioriteReappro;
import com.smartstock.entity.Produit;

import java.math.BigDecimal;

/**
 * Une recommandation de reapprovisionnement, expliquee.
 *
 * <p>Chaque champ correspond a une colonne de la page Smart Replenishment.
 * Le champ {@code explication} est un texte lisible qui decrit le calcul :
 * c'est lui qui rend le moteur « explicable » devant le jury.</p>
 */
public record SuggestionReappro(
        Produit produit,
        int stock,
        double consommationMoyenne,
        double ecartType,
        int stockSecurite,
        int pointCommande,
        Double couvertureJours,
        int quantiteRecommandee,
        PrioriteReappro priorite,
        String explication,
        BigDecimal valeurEstimee) {

    public Produit getProduit() {
        return produit;
    }

    public int getStock() {
        return stock;
    }

    public double getConsommationMoyenne() {
        return consommationMoyenne;
    }

    public double getEcartType() {
        return ecartType;
    }

    public int getStockSecurite() {
        return stockSecurite;
    }

    public int getPointCommande() {
        return pointCommande;
    }

    public Double getCouvertureJours() {
        return couvertureJours;
    }

    public int getQuantiteRecommandee() {
        return quantiteRecommandee;
    }

    public PrioriteReappro getPriorite() {
        return priorite;
    }

    public String getExplication() {
        return explication;
    }

    public BigDecimal getValeurEstimee() {
        return valeurEstimee;
    }

    public boolean isCommandeUtile() {
        return quantiteRecommandee > 0;
    }

    public int getNombrePacks() {
        int pack = produit.getPackSize() > 0 ? produit.getPackSize() : 1;
        return (int) Math.ceil((double) quantiteRecommandee / pack);
    }
}
