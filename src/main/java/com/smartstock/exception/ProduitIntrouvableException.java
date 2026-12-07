package com.smartstock.exception;

/**
 * Exception levée lorsqu'un produit recherché n'existe pas dans le stock.
 *
 * <p>بالدارجة: كي نلوّجو على منتج بالـ identifiant متاعو وما نلقاوهش،
 * نرميو هذي الـ exception باش المستعمل يفهم اللي المنتج ما موجودش.</p>
 */
public class ProduitIntrouvableException extends RuntimeException {

    public ProduitIntrouvableException(String message) {
        super(message);
    }

    public ProduitIntrouvableException(int produitId) {
        super("Aucun produit trouvé avec l'identifiant " + produitId + ".");
    }
}
