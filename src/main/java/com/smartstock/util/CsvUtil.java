package com.smartstock.util;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Petit utilitaire CSV (séparateur {@code ;}) utilisé par la sauvegarde.
 *
 * <p>Un champ contenant le séparateur, un guillemet ou un saut de ligne est
 * entouré de guillemets et ses guillemets internes sont doublés, comme le
 * prévoit le format CSV classique. Cela permet de sauvegarder des noms de
 * produits comme {@code Café; "spécial"} sans casser le fichier.</p>
 *
 * <p>بالدارجة: كان اسم المنتج فيه ; ولا "، نكتبوه بين التنصيص
 * باش الملف ما يتلخبطش وقت القراءة. هذي قاعدة CSV معروفة.</p>
 */
public final class CsvUtil {

    public static final char SEPARATEUR = ';';

    private CsvUtil() {
        // Classe utilitaire : aucune instance n'est nécessaire.
    }

    /**
     * Transforme une liste de valeurs en une ligne CSV.
     */
    public static String formaterLigne(List<String> valeurs) {
        if (valeurs == null) {
            return "";
        }
        return valeurs.stream()
                .map(CsvUtil::echapper)
                .collect(Collectors.joining(String.valueOf(SEPARATEUR)));
    }

    /**
     * Découpe une ligne CSV en respectant les champs entre guillemets.
     */
    public static List<String> decouper(String ligne) {
        List<String> valeurs = new ArrayList<>();
        if (ligne == null || ligne.isEmpty()) {
            valeurs.add("");
            return valeurs;
        }

        StringBuilder courant = new StringBuilder();
        boolean entreGuillemets = false;

        for (int i = 0; i < ligne.length(); i++) {
            char caractere = ligne.charAt(i);
            if (entreGuillemets) {
                if (caractere == '"') {
                    if (i + 1 < ligne.length() && ligne.charAt(i + 1) == '"') {
                        courant.append('"');
                        i++;
                    } else {
                        entreGuillemets = false;
                    }
                } else {
                    courant.append(caractere);
                }
            } else if (caractere == '"') {
                entreGuillemets = true;
            } else if (caractere == SEPARATEUR) {
                valeurs.add(courant.toString());
                courant.setLength(0);
            } else {
                courant.append(caractere);
            }
        }
        valeurs.add(courant.toString());
        return valeurs;
    }

    private static String echapper(String valeur) {
        String texte = valeur == null ? "" : valeur;
        boolean needsQuotes = texte.indexOf(SEPARATEUR) >= 0
                || texte.indexOf('"') >= 0
                || texte.indexOf('\n') >= 0
                || texte.indexOf('\r') >= 0;
        return needsQuotes ? '"' + texte.replace("\"", "\"\"") + '"' : texte;
    }
}
