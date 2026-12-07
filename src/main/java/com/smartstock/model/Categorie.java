package com.smartstock.model;

import com.smartstock.exception.DonneeInvalideException;

/**
 * Catégories de produits disponibles dans SmartStock.
 *
 * <p>Une énumération est parfaite ici : la liste des catégories est fermée et
 * connue à l'avance, ce qui évite les fautes de frappe et les valeurs aberrantes.</p>
 *
 * <p>بالدارجة: بدل ما نكتبو «أكل» ولا «ماكلة» ولا «alimentation»،
 * حصرنا الأصناف في ليستة ثابتة. هكا البيانات تكون نظيفة وموحّدة.</p>
 */
public enum Categorie {

    ALIMENTATION("Alimentation"),
    BOISSONS("Boissons"),
    HYGIENE("Hygiène"),
    ELECTRONIQUE("Électronique"),
    QUINCAILLERIE("Quincaillerie"),
    AUTRE("Autre");

    private final String libelle;

    Categorie(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }

    /**
     * Retrouve une catégorie à partir de son libellé français ou de son nom technique.
     *
     * @param texte libellé (« Hygiène ») ou nom de constante (« HYGIENE »)
     * @return la catégorie correspondante
     * @throws DonneeInvalideException si aucune catégorie ne correspond
     */
    public static Categorie depuis(String texte) {
        if (texte == null || texte.isBlank()) {
            throw new DonneeInvalideException("La catégorie est obligatoire.");
        }
        String recherche = texte.trim();
        for (Categorie categorie : values()) {
            if (categorie.libelle.equalsIgnoreCase(recherche)
                    || categorie.name().equalsIgnoreCase(recherche)) {
                return categorie;
            }
        }
        throw new DonneeInvalideException("Catégorie inconnue : « " + recherche
                + " ». Catégories valides : " + listeLibelles() + ".");
    }

    /**
     * @return les libellés de toutes les catégories, séparés par des virgules
     */
    public static String listeLibelles() {
        StringBuilder resultat = new StringBuilder();
        Categorie[] categories = values();
        for (int i = 0; i < categories.length; i++) {
            if (i > 0) {
                resultat.append(", ");
            }
            resultat.append(categories[i].libelle);
        }
        return resultat.toString();
    }
}
