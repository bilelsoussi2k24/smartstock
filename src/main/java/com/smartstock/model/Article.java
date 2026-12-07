package com.smartstock.model;

import com.smartstock.util.ValidationUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Classe abstraite représentant un article géré en stock.
 *
 * <p>Elle factorise les données communes à tous les articles : identifiant,
 * nom, prix unitaire, quantité en stock et seuil d'alerte. Les attributs sont
 * privés (encapsulation) et accessibles uniquement via des getters/setters
 * qui valident les valeurs.</p>
 *
 * <p>Héritage : {@link Produit} étend cette classe et doit implémenter
 * {@link #getDescription()}. La classe ne peut pas être instanciée directement.</p>
 *
 * <p>بالدارجة: هذي الكلاسة «الأم» فيها كل شيء مشترك بين المنتجات:
 * الاسم، السعر، الكمية وأقل كمية قبل ما يطلع التنبيه. المتغيرات كلها private،
 * وكل شيء يعدّي عبر getters/setters اللي يتأكدو من صحة القيمة.
 * ما نعملوش objet منها مباشرة، نستعملو Produit.</p>
 */
public abstract class Article {

    private final int id;
    private String nom;
    private BigDecimal prixUnitaire;
    private int quantiteStock;
    private int seuilAlerte;

    /**
     * @param id            identifiant unique (0 pour un article pas encore enregistré)
     * @param nom           nom de l'article
     * @param prixUnitaire  prix unitaire strictement positif
     * @param quantiteStock quantité disponible (positive ou nulle)
     * @param seuilAlerte   quantité minimale avant alerte (positive ou nulle)
     */
    protected Article(int id, String nom, BigDecimal prixUnitaire, int quantiteStock, int seuilAlerte) {
        if (id < 0) {
            throw new IllegalArgumentException("L'identifiant d'un article ne peut pas être négatif.");
        }
        this.id = id;
        setNom(nom);
        setPrixUnitaire(prixUnitaire);
        setQuantiteStock(quantiteStock);
        setSeuilAlerte(seuilAlerte);
    }

    public int getId() {
        return id;
    }

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = ValidationUtil.validerTexte(nom, "nom");
    }

    public BigDecimal getPrixUnitaire() {
        return prixUnitaire;
    }

    public void setPrixUnitaire(BigDecimal prixUnitaire) {
        this.prixUnitaire = ValidationUtil.validerPrix(prixUnitaire, "prix unitaire");
    }

    public int getQuantiteStock() {
        return quantiteStock;
    }

    public void setQuantiteStock(int quantiteStock) {
        this.quantiteStock = ValidationUtil.validerQuantite(quantiteStock, "quantité en stock");
    }

    public int getSeuilAlerte() {
        return seuilAlerte;
    }

    public void setSeuilAlerte(int seuilAlerte) {
        this.seuilAlerte = ValidationUtil.validerQuantite(seuilAlerte, "seuil d'alerte");
    }

    /**
     * @return {@code true} si la quantité disponible a atteint (ou passé) le seuil d'alerte
     */
    public boolean estEnAlerte() {
        return quantiteStock <= seuilAlerte;
    }

    /**
     * @return valeur financière du stock de cet article (prix × quantité)
     */
    public BigDecimal valeurStock() {
        return prixUnitaire.multiply(BigDecimal.valueOf(quantiteStock)).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Description métier de l'article, implémentée par les classes filles (polymorphisme).
     */
    public abstract String getDescription();

    @Override
    public boolean equals(Object autre) {
        if (this == autre) {
            return true;
        }
        if (!(autre instanceof Article article)) {
            return false;
        }
        return id == article.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Article #" + id + " - " + nom + " - " + prixUnitaire.toPlainString()
                + " DT - stock " + quantiteStock;
    }
}
