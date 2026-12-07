package com.smartstock.model;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Regroupement de tous les indicateurs du tableau de bord.
 *
 * <p>Un {@code record} est adapté : c'est un objet de données immuable, sans
 * logique métier. Les listes et la map sont copiées dans le constructeur pour
 * que le tableau de bord ne puisse pas être modifié de l'extérieur.</p>
 *
 * <p>بالدارجة: هذي كلاسة صغيرة تجمع أرقام لوحة القيادة في مكان واحد:
 * عدد المنتجات، البيوع، رقم المعاملات، المخزون... والـ record تخليها
 * ما تتبدلش من بعد ما تتحسب.</p>
 *
 * @param nombreProduits       nombre de produits du catalogue
 * @param nombreVentes         nombre de ventes enregistrées
 * @param chiffreAffaires      chiffre d'affaires cumulé
 * @param panierMoyen          chiffre d'affaires moyen par vente
 * @param valeurStock          valeur financière du stock restant
 * @param quantiteVendue       nombre total d'unités vendues
 * @param produitsEnRupture    produits dont le stock est à zéro
 * @param produitsStockFaible  produits dont le stock est bas mais non nul
 * @param topProduits          classement (nom → quantité vendue), ordre conservé
 */
public record TableauDeBord(
        int nombreProduits,
        int nombreVentes,
        BigDecimal chiffreAffaires,
        BigDecimal panierMoyen,
        BigDecimal valeurStock,
        int quantiteVendue,
        List<Produit> produitsEnRupture,
        List<Produit> produitsStockFaible,
        Map<String, Integer> topProduits) {

    public TableauDeBord {
        produitsEnRupture = List.copyOf(produitsEnRupture);
        produitsStockFaible = List.copyOf(produitsStockFaible);
        topProduits = Collections.unmodifiableMap(new LinkedHashMap<>(topProduits));
    }
}
