package com.smartstock.entity;

/** Niveau d'urgence d'une recommandation de reapprovisionnement. */
public enum PrioriteReappro {

    CRITICAL("Critique", "badge-danger", 4),
    HIGH("Eleve", "badge-warn", 3),
    MEDIUM("Moyen", "badge-blue", 2),
    LOW("Faible", "badge-neutral", 1),
    NORMAL("Normal", "badge-ok", 0);

    private final String libelle;
    private final String style;
    private final int rang;

    PrioriteReappro(String libelle, String style, int rang) {
        this.libelle = libelle;
        this.style = style;
        this.rang = rang;
    }

    public String getLibelle() {
        return libelle;
    }

    public String getStyle() {
        return style;
    }

    /** Rang de tri : 4 = le plus urgent, 0 = aucun besoin. */
    public int getRang() {
        return rang;
    }

    public boolean isActionRequise() {
        return this == CRITICAL || this == HIGH || this == MEDIUM;
    }
}
