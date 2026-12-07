package com.smartstock.model;

import com.smartstock.exception.DonneeInvalideException;

import java.math.BigDecimal;

/**
 * Produit commercial géré par SmartStock.
 *
 * <p>Hérite de {@link Article} : elle récupère l'identifiant, le nom, le prix,
 * la quantité et le seuil d'alerte, puis ajoute sa propre donnée, la
 * {@link Categorie}.</p>
 *
 * <p>بالدارجة: المنتج هو article فيه زيادة الصنف (catégorie).
 * الوراثة خلّاتنا ما نعاودوش نكتبو نفس المتغيرات، زدنا غير الصنف.</p>
 */
public class Produit extends Article {

    private Categorie categorie;

    /**
     * Crée un produit déjà identifié (utilisé lors d'un chargement ou d'une copie).
     */
    public Produit(int id, String nom, Categorie categorie, BigDecimal prixUnitaire,
                   int quantiteStock, int seuilAlerte) {
        super(id, nom, prixUnitaire, quantiteStock, seuilAlerte);
        setCategorie(categorie);
    }

    /**
     * Crée un nouveau produit : l'identifiant (0) sera attribué par le service.
     */
    public Produit(String nom, Categorie categorie, BigDecimal prixUnitaire,
                   int quantiteStock, int seuilAlerte) {
        this(0, nom, categorie, prixUnitaire, quantiteStock, seuilAlerte);
    }

    public Categorie getCategorie() {
        return categorie;
    }

    public void setCategorie(Categorie categorie) {
        if (categorie == null) {
            throw new DonneeInvalideException("La catégorie du produit est obligatoire.");
        }
        this.categorie = categorie;
    }

    @Override
    public String getDescription() {
        return "Produit « " + getNom() + " » [" + categorie.getLibelle() + "]";
    }

    @Override
    public String toString() {
        return super.toString() + " (" + categorie.getLibelle() + ")";
    }
}
