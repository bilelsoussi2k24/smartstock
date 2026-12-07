package com.smartstock.entity;

/** Etat d'une vente : payee normalement, ou entierement retournee. */
public enum StatutVente {

    PAYEE("Payee", "badge-ok"),
    RETOURNEE("Retournee", "badge-neutral");

    private final String libelle;
    private final String style;

    StatutVente(String libelle, String style) {
        this.libelle = libelle;
        this.style = style;
    }

    public String getLibelle() {
        return libelle;
    }

    public String getStyle() {
        return style;
    }
}
