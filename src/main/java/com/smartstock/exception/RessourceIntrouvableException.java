package com.smartstock.exception;

/** Ressource demandee inexistante en base (produit, categorie, vente...). */
public class RessourceIntrouvableException extends RuntimeException {

    public RessourceIntrouvableException(String message) {
        super(message);
    }
}
