package com.smartstock.entity;

/**
 * Nature d'un mouvement de stock.
 *
 * <p>Chaque variation de {@code quantiteStock} doit pouvoir etre expliquee.
 * Ces cinq types couvrent tous les cas de l'application :</p>
 *
 * <ul>
 *   <li>{@code STOCK_INITIAL} : quantite saisie a la creation du produit ;</li>
 *   <li>{@code PURCHASE} : entree de marchandise (reception d'une commande) ;</li>
 *   <li>{@code SALE} : sortie provoquee par une vente ;</li>
 *   <li>{@code ADJUSTMENT} : correction d'inventaire (erreur de saisie, casse) ;</li>
 *   <li>{@code RETURN} : retour d'une vente, la marchandise revient en stock.</li>
 * </ul>
 */
public enum MovementType {

    STOCK_INITIAL("Stock initial", "bi-box"),
    PURCHASE("Entree / achat", "bi-truck"),
    SALE("Vente", "bi-cart-check"),
    ADJUSTMENT("Ajustement", "bi-sliders"),
    RETURN("Retour", "bi-arrow-counterclockwise");

    private final String libelle;
    private final String icone;

    MovementType(String libelle, String icone) {
        this.libelle = libelle;
        this.icone = icone;
    }

    public String getLibelle() {
        return libelle;
    }

    public String getIcone() {
        return icone;
    }

    /** Sens du mouvement : +1 pour une entree, -1 pour une sortie. */
    public int getSens() {
        return switch (this) {
            case PURCHASE, RETURN, STOCK_INITIAL -> 1;
            case SALE, ADJUSTMENT -> -1;
        };
    }

    public boolean isEntree() {
        return getSens() > 0;
    }
}
