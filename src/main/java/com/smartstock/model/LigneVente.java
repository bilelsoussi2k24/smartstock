package com.smartstock.model;

import com.smartstock.exception.DonneeInvalideException;
import com.smartstock.util.ValidationUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Une ligne de vente : un produit, une quantité et le prix appliqué au moment
 * de la vente.
 *
 * <p>Le prix est « photographié » lors de la vente : si le prix du produit
 * change plus tard, l'historique reste correct. Les attributs sont
 * {@code final} : une ligne de vente ne se modifie pas après création.</p>
 *
 * <p>بالدارجة: كل سطر في الفاتورة فيه المنتج، الكمية والسعر وقت البيع.
 * نحفظو السعر القديم باش تاريخ الفواتير ما يتبدلش كي نبدلو السعر
 * في المنتج من بعد. الكلاسة ما تتبدلش (immutable).</p>
 */
public class LigneVente {

    private final Produit produit;
    private final int quantite;
    private final BigDecimal prixUnitaire;

    /**
     * Crée une ligne au prix actuel du produit.
     */
    public LigneVente(Produit produit, int quantite) {
        this(produit, quantite, produit != null ? produit.getPrixUnitaire() : null);
    }

    /**
     * Crée une ligne avec un prix explicitement figé.
     */
    public LigneVente(Produit produit, int quantite, BigDecimal prixUnitaire) {
        if (produit == null) {
            throw new DonneeInvalideException("Le produit d'une ligne de vente est obligatoire.");
        }
        this.produit = produit;
        this.quantite = ValidationUtil.validerQuantitePositive(quantite, "quantité");
        this.prixUnitaire = ValidationUtil.validerPrix(prixUnitaire, "prix unitaire");
    }

    public Produit getProduit() {
        return produit;
    }

    public int getQuantite() {
        return quantite;
    }

    public BigDecimal getPrixUnitaire() {
        return prixUnitaire;
    }

    /**
     * @return prix unitaire × quantité, arrondi à 2 décimales
     */
    public BigDecimal getTotal() {
        return prixUnitaire.multiply(BigDecimal.valueOf(quantite)).setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public boolean equals(Object autre) {
        if (this == autre) {
            return true;
        }
        if (!(autre instanceof LigneVente ligne)) {
            return false;
        }
        return quantite == ligne.quantite
                && prixUnitaire.equals(ligne.prixUnitaire)
                && produit.equals(ligne.produit);
    }

    @Override
    public int hashCode() {
        return Objects.hash(produit, quantite, prixUnitaire);
    }

    @Override
    public String toString() {
        return produit.getNom() + " x " + quantite + " = " + getTotal().toPlainString() + " DT";
    }
}
