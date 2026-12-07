package com.smartstock.web.dto;

import java.util.List;

/**
 * Reponse de l'assistant, prete a etre affichee dans le chat.
 *
 * @param intention  code interne de la question reconnue (ex. RUPTURES)
 * @param titre      titre court de la reponse
 * @param texte      explication en langage naturel
 * @param colonnes   entetes du tableau (vide si aucun tableau)
 * @param lignes     lignes du tableau, deja formatees
 * @param alertes    messages d'alerte (ruptures, urgences)
 * @param suggestions questions de suivi proposees
 * @param source     LOCAL (moteur de regles) ou LOCAL+IA (synthese externe)
 */
public record AIStockResponse(
        String intention,
        String titre,
        String texte,
        List<String> colonnes,
        List<List<String>> lignes,
        List<String> alertes,
        List<String> suggestions,
        String source) {

    /** Reponse calculee localement (sans synthese externe). */
    public AIStockResponse(String intention, String titre, String texte,
                           List<String> colonnes, List<List<String>> lignes,
                           List<String> alertes, List<String> suggestions) {
        this(intention, titre, texte, colonnes, lignes, alertes, suggestions, "LOCAL");
    }

    public boolean hasTable() {
        return colonnes != null && !colonnes.isEmpty() && lignes != null && !lignes.isEmpty();
    }
}
