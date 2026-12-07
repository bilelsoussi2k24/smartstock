package com.smartstock.util;

import java.util.List;

/**
 * Gestion des couleurs ANSI de la console.
 *
 * <p>Les couleurs sont activées uniquement si le terminal semble les supporter
 * (Windows Terminal, Git Bash, Linux, macOS…) et si la variable d'environnement
 * {@code NO_COLOR} n'est pas définie. Dans tous les autres cas — ou avec
 * l'option {@code --sans-couleur} — les méthodes renvoient le texte brut :
 * l'application reste parfaitement lisible.</p>
 *
 * <p>بالدارجة: الألوان يظهرو كان كان الـ terminal يقبلهم. كان cmd القديم
 * ولا كان المستعمل كتب --sans-couleur، البرنامج يرجع يكتب بلا ألوان
 * وبلا رموز غريبة، وكل شيء يبقى مقروء.</p>
 */
public final class Ansi {

    private static final String ESC = "\u001B[";
    private static final String REINITIALISER = ESC + "0m";
    private static final String GRAS = ESC + "1m";
    private static final String ROUGE = ESC + "31m";
    private static final String VERT = ESC + "32m";
    private static final String JAUNE = ESC + "33m";
    private static final String BLEU = ESC + "34m";
    private static final String MAGENTA = ESC + "35m";
    private static final String CYAN = ESC + "36m";
    private static final String GRIS = ESC + "90m";

    private static boolean actif;

    private Ansi() {
        // Classe utilitaire : aucune instance n'est nécessaire.
    }

    /**
     * Configure les couleurs à partir des arguments du programme.
     *
     * <p>Options reconnues : {@code --couleur} / {@code --color} pour forcer,
     * {@code --sans-couleur} / {@code --no-color} pour désactiver.</p>
     */
    public static void initialiser(String[] arguments) {
        List<String> options = arguments == null ? List.of() : List.of(arguments);
        boolean forcees = options.contains("--couleur") || options.contains("--color");
        boolean desactivees = options.contains("--sans-couleur") || options.contains("--no-color");
        actif = forcees || (!desactivees && supporteCouleurs());
    }

    public static boolean estActif() {
        return actif;
    }

    private static boolean supporteCouleurs() {
        if (System.getenv("NO_COLOR") != null) {
            return false;
        }
        String terminal = System.getenv("TERM");
        if (terminal != null && terminal.equalsIgnoreCase("dumb")) {
            return false;
        }
        if (System.getenv("WT_SESSION") != null) {
            return true; // Windows Terminal
        }
        if (System.getenv("ANSICON") != null) {
            return true;
        }
        if ("ON".equalsIgnoreCase(System.getenv("ConEmuANSI"))) {
            return true;
        }
        return terminal != null && !terminal.isBlank(); // Git Bash, Linux, macOS
    }

    public static String gras(String texte) {
        return appliquer(texte, GRAS);
    }

    public static String rouge(String texte) {
        return appliquer(texte, ROUGE);
    }

    public static String vert(String texte) {
        return appliquer(texte, VERT);
    }

    public static String jaune(String texte) {
        return appliquer(texte, JAUNE);
    }

    public static String bleu(String texte) {
        return appliquer(texte, BLEU);
    }

    public static String magenta(String texte) {
        return appliquer(texte, MAGENTA);
    }

    public static String cyan(String texte) {
        return appliquer(texte, CYAN);
    }

    public static String gris(String texte) {
        return appliquer(texte, GRIS);
    }

    /**
     * Style des titres : gras + cyan.
     */
    public static String titre(String texte) {
        return appliquer(texte, GRAS + CYAN);
    }

    private static String appliquer(String texte, String code) {
        if (texte == null) {
            return "";
        }
        return actif ? code + texte + REINITIALISER : texte;
    }
}
