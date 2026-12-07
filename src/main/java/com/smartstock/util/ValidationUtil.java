package com.smartstock.util;

import com.smartstock.exception.DonneeInvalideException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Boîte à outils de validation des données de SmartStock.
 *
 * <p>Cette classe est {@code final} et son constructeur est privé : elle ne
 * contient que des méthodes statiques, on ne peut donc pas en créer d'objet.</p>
 *
 * <p>بالدارجة: هذي classe فيها أدوات صغيرة نستعملوها في كل بلاصة:
 * نتأكدو اللي النص ما هوش فارغ، السعر أكبر من صفر، الكمية ما تكونش سالبة،
 * ونحوّلو النص اللي يكتبو المستعمل إلى رقم.</p>
 */
public final class ValidationUtil {

    private ValidationUtil() {
        // Classe utilitaire : aucune instance n'est nécessaire.
    }

    /**
     * Vérifie qu'un texte n'est ni null ni composé uniquement d'espaces.
     *
     * @param valeur    texte à vérifier
     * @param nomChamp  nom du champ utilisé dans le message d'erreur
     * @return le texte nettoyé (sans espaces au début et à la fin)
     * @throws DonneeInvalideException si le texte est vide
     */
    public static String validerTexte(String valeur, String nomChamp) {
        if (valeur == null || valeur.isBlank()) {
            throw new DonneeInvalideException("Le champ « " + nomChamp + " » est obligatoire.");
        }
        return valeur.trim();
    }

    /**
     * Vérifie qu'un prix est strictement positif, puis l'arrondit à 2 décimales.
     *
     * @throws DonneeInvalideException si le prix est null ou inférieur ou égal à 0
     */
    public static BigDecimal validerPrix(BigDecimal prix, String nomChamp) {
        if (prix == null) {
            throw new DonneeInvalideException("Le champ « " + nomChamp + " » est obligatoire.");
        }
        if (prix.signum() <= 0) {
            throw new DonneeInvalideException("Le champ « " + nomChamp + " » doit être supérieur à 0.");
        }
        return prix.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Vérifie qu'une quantité est positive ou nulle (stock, seuil d'alerte).
     *
     * @throws DonneeInvalideException si la quantité est négative
     */
    public static int validerQuantite(int quantite, String nomChamp) {
        if (quantite < 0) {
            throw new DonneeInvalideException("Le champ « " + nomChamp + " » ne peut pas être négatif.");
        }
        return quantite;
    }

    /**
     * Vérifie qu'une quantité est strictement positive (ligne de vente, entrée de stock).
     *
     * @throws DonneeInvalideException si la quantité est nulle ou négative
     */
    public static int validerQuantitePositive(int quantite, String nomChamp) {
        if (quantite <= 0) {
            throw new DonneeInvalideException("Le champ « " + nomChamp + " » doit être supérieur à 0.");
        }
        return quantite;
    }

    /**
     * Convertit un texte saisi au clavier en nombre entier.
     *
     * @throws DonneeInvalideException si le texte est vide ou n'est pas un entier
     */
    public static int lireEntier(String texte, String nomChamp) {
        String valeur = validerTexte(texte, nomChamp);
        try {
            return Integer.parseInt(valeur);
        } catch (NumberFormatException e) {
            throw new DonneeInvalideException(
                    "« " + valeur + " » n'est pas un nombre entier valide pour le champ « " + nomChamp + " ».");
        }
    }

    /**
     * Convertit un texte saisi au clavier en montant décimal.
     * La virgule française est acceptée (ex. {@code 12,50}).
     *
     * @throws DonneeInvalideException si le texte est vide ou n'est pas un nombre
     */
    public static BigDecimal lireMontant(String texte, String nomChamp) {
        String valeur = validerTexte(texte, nomChamp).replace(',', '.');
        try {
            return new BigDecimal(valeur);
        } catch (NumberFormatException e) {
            throw new DonneeInvalideException(
                    "« " + valeur + " » n'est pas un montant valide pour le champ « " + nomChamp + " ».");
        }
    }
}
