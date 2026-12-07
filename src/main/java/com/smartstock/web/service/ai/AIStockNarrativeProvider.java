package com.smartstock.web.service.ai;

import java.util.Optional;

/**
 * Fournisseur optionnel de synthese en langage naturel.
 *
 * <p>Le moteur de regles calcule d'abord tous les faits a partir de la base.
 * Ce fournisseur peut ensuite reformuler ces faits ; il ne doit jamais
 * inventer de chiffres. Sans configuration, il est simplement inactif et
 * l'assistant continue de fonctionner en local.</p>
 */
public interface AIStockNarrativeProvider {

    /** Vrai si une cle API est fournie et si l'option est active. */
    boolean estConfigure();

    /** Nom lisible du modele, affiche dans l'interface. */
    String nomModele();

    /**
     * Complete une reponse par une courte synthese.
     *
     * @param question question d'origine de l'administrateur
     * @param faits    faits deja calcules (texte court, sans donnee sensible)
     * @return la synthese, ou vide si le fournisseur est indisponible
     */
    Optional<String> completer(String question, String faits);
}
