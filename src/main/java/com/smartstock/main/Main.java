package com.smartstock.main;

import com.smartstock.exception.DonneeInvalideException;
import com.smartstock.exception.ProduitIntrouvableException;
import com.smartstock.exception.StockInsuffisantException;
import com.smartstock.exception.StockageException;
import com.smartstock.model.Categorie;
import com.smartstock.model.LigneVente;
import com.smartstock.model.Produit;
import com.smartstock.model.TableauDeBord;
import com.smartstock.model.Vente;
import com.smartstock.service.ProduitService;
import com.smartstock.service.StatistiqueService;
import com.smartstock.service.StockService;
import com.smartstock.service.VenteService;
import com.smartstock.storage.CsvStorage;
import com.smartstock.util.Ansi;
import com.smartstock.util.ValidationUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

/**
 * Point d'entrée de l'application console SmartStock.
 *
 * <p>Cette classe contient uniquement l'interface utilisateur (affichage et
 * saisies). Toute la logique métier est déléguée aux services, et la
 * persistance à {@link CsvStorage}.</p>
 *
 * <p>بالدارجة: هذي هي الواجهة متاع البرنامج. هي تقرا اللي يكتب المستعمل
 * وتعرض النتائج، أما الحساب الحقيقي يقع في الـ services والحفظ في CsvStorage.
 * هكا الكود منظم وساهل نصلحوه.</p>
 */
public class Main {

    private static final String SEPARATEUR = "====================================";
    private static final String DEVISE = "DT";
    private static final String DOSSIER_DEFAUT = "data";
    private static final String DOSSIER_EXPORT_DEFAUT = "export";

    private final Scanner scanner;
    private final CsvStorage stockage;
    private final ProduitService produitService;
    private final StockService stockService;
    private final VenteService venteService;
    private final StatistiqueService statistiqueService;

    public Main(Scanner scanner, CsvStorage stockage) {
        if (scanner == null) {
            throw new IllegalArgumentException("Le scanner de saisie est obligatoire.");
        }
        if (stockage == null) {
            throw new IllegalArgumentException("Le stockage est obligatoire.");
        }
        this.scanner = scanner;
        this.stockage = stockage;
        this.produitService = new ProduitService();
        this.stockService = new StockService(produitService);
        this.venteService = new VenteService(produitService, stockService);
        this.statistiqueService = new StatistiqueService(venteService, produitService, stockService);
    }

    public static void main(String[] args) {
        Ansi.initialiser(args);
        try (Scanner scanner = new Scanner(System.in)) {
            new Main(scanner, new CsvStorage(Path.of(DOSSIER_DEFAUT))).demarrer();
        }
    }

    /**
     * Charge les données sauvegardées puis lance la boucle principale du menu.
     */
    public void demarrer() {
        chargerDonnees();

        boolean continuer = true;
        while (continuer) {
            afficherMenu();
            int choix = lireChoix();
            try {
                switch (choix) {
                    case 1 -> ajouterProduit();
                    case 2 -> afficherCatalogue();
                    case 3 -> rechercherProduit();
                    case 4 -> modifierProduit();
                    case 5 -> supprimerProduit();
                    case 6 -> effectuerVente();
                    case 7 -> afficherHistorique();
                    case 8 -> afficherAlertes();
                    case 9 -> afficherTableauDeBord();
                    case 10 -> sauvegarderEtExporter();
                    case 0 -> {
                        sauvegarder();
                        continuer = false;
                        System.out.println();
                        System.out.println(Ansi.vert("Merci d'avoir utilisé SmartStock. À bientôt !"));
                    }
                    default -> System.out.println(Ansi.rouge(
                            "Choix invalide : veuillez saisir un nombre entre 0 et 10."));
                }
            } catch (DonneeInvalideException | ProduitIntrouvableException | StockInsuffisantException e) {
                afficherErreur(e.getMessage());
            }
        }
    }

    // ------------------------------------------------------------------
    // Menu et affichages généraux
    // ------------------------------------------------------------------

    private void afficherMenu() {
        System.out.println();
        System.out.println(Ansi.gris(SEPARATEUR));
        System.out.println(Ansi.titre("              SMARTSTOCK"));
        System.out.println(Ansi.titre("           GESTION DE STOCK"));
        System.out.println(Ansi.gris(SEPARATEUR));
        System.out.println();
        System.out.println(" 1. Ajouter un produit");
        System.out.println(" 2. Afficher / trier les produits");
        System.out.println(" 3. Rechercher un produit");
        System.out.println(" 4. Modifier un produit");
        System.out.println(" 5. Supprimer un produit");
        System.out.println(" 6. Effectuer une vente");
        System.out.println(" 7. Afficher l'historique des ventes");
        System.out.println(" 8. Consulter les alertes de stock");
        System.out.println(" 9. Tableau de bord et statistiques");
        System.out.println("10. Sauvegarder et exporter en CSV");
        System.out.println(" 0. Quitter");
        System.out.println();
        System.out.println(Ansi.gris(SEPARATEUR));
        System.out.print("Votre choix : ");
    }

    private void afficherErreur(String message) {
        System.out.println();
        System.out.println(Ansi.rouge("[ERREUR] " + message));
    }

    private void afficherSucces(String message) {
        System.out.println(Ansi.vert("[OK] " + message));
    }

    private String formaterMontant(BigDecimal montant) {
        return String.format("%,.2f", montant);
    }

    private String tronquer(String texte, int longueur) {
        if (texte == null) {
            return "";
        }
        return texte.length() <= longueur ? texte : texte.substring(0, longueur - 3) + "...";
    }

    // ------------------------------------------------------------------
    // Persistance
    // ------------------------------------------------------------------

    private void chargerDonnees() {
        try {
            CsvStorage.RapportChargement rapport = stockage.charger(produitService, venteService);
            if (rapport.aucuneDonnee()) {
                System.out.println(Ansi.gris("Aucune donnée sauvegardée : démarrage avec un stock vide."));
            } else {
                System.out.println(Ansi.vert("Données chargées : " + rapport.nombreProduits()
                        + " produit(s), " + rapport.nombreVentes() + " vente(s) depuis « "
                        + stockage.getDossier() + " »."));
            }
            for (String avertissement : rapport.avertissements()) {
                System.out.println(Ansi.jaune("  ! " + avertissement));
            }
        } catch (StockageException e) {
            afficherErreur(e.getMessage());
        }
    }

    /**
     * Sauvegarde silencieuse après chaque modification. Une erreur d'écriture
     * ne doit pas fermer l'application : elle est signalée et le travail continue.
     */
    private void sauvegarder() {
        try {
            stockage.sauvegarder(produitService, venteService);
        } catch (StockageException e) {
            afficherErreur(e.getMessage());
        }
    }

    private void sauvegarderEtExporter() {
        sauvegarder();
        String saisie = lireTexte("Dossier d'export CSV [" + DOSSIER_EXPORT_DEFAUT + "] : ");
        Path destination = Path.of(saisie.isEmpty() ? DOSSIER_EXPORT_DEFAUT : saisie);
        try {
            stockage.exporter(destination, produitService, venteService);
            afficherSucces("Export CSV dans « " + destination.toAbsolutePath() + " » : "
                    + produitService.nombreProduits() + " produit(s), "
                    + venteService.nombreVentes() + " vente(s).");
        } catch (StockageException e) {
            afficherErreur(e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // Saisies
    // ------------------------------------------------------------------

    private String lireTexte(String invitation) {
        System.out.print(invitation);
        if (!scanner.hasNextLine()) {
            return "";
        }
        return scanner.nextLine().trim();
    }

    private int lireChoix() {
        try {
            return ValidationUtil.lireEntier(lireTexte(""), "choix");
        } catch (DonneeInvalideException e) {
            return -1;
        }
    }

    private Categorie demanderCategorie() {
        Categorie[] categories = Categorie.values();
        System.out.println("Catégories disponibles :");
        for (int i = 0; i < categories.length; i++) {
            System.out.println("  " + (i + 1) + ". " + categories[i].getLibelle());
        }
        return resoudreCategorie(lireTexte("Catégorie (numéro ou nom) : "));
    }

    private Categorie resoudreCategorie(String saisie) {
        String texte = saisie.trim();
        if (texte.isEmpty()) {
            throw new DonneeInvalideException("La catégorie est obligatoire.");
        }
        Categorie[] categories = Categorie.values();
        try {
            int numero = Integer.parseInt(texte);
            if (numero < 1 || numero > categories.length) {
                throw new DonneeInvalideException(
                        "Le numéro de catégorie doit être compris entre 1 et " + categories.length + ".");
            }
            return categories[numero - 1];
        } catch (NumberFormatException e) {
            return Categorie.depuis(texte);
        }
    }

    // ------------------------------------------------------------------
    // 1. Ajouter un produit
    // ------------------------------------------------------------------

    private void ajouterProduit() {
        System.out.println();
        System.out.println(Ansi.titre("--- Ajout d'un produit ---"));
        String nom = lireTexte("Nom du produit : ");
        Categorie categorie = demanderCategorie();
        BigDecimal prix = ValidationUtil.lireMontant(lireTexte("Prix unitaire (" + DEVISE + ") : "), "prix unitaire");
        int quantite = ValidationUtil.lireEntier(lireTexte("Quantité initiale en stock : "), "quantité");
        int seuil = ValidationUtil.lireEntier(lireTexte("Seuil d'alerte (stock minimal) : "), "seuil d'alerte");

        Produit produit = new Produit(nom, categorie, prix, quantite, seuil);
        Produit enregistre = produitService.ajouterProduit(produit);
        sauvegarder();

        afficherSucces("Produit ajouté avec l'identifiant " + enregistre.getId()
                + " : " + enregistre.getNom() + " (" + enregistre.getCategorie().getLibelle() + ").");
    }

    // ------------------------------------------------------------------
    // 2. Afficher / trier / filtrer les produits
    // ------------------------------------------------------------------

    private void afficherCatalogue() {
        while (true) {
            System.out.println();
            System.out.println(Ansi.titre("--- Catalogue des produits ---"));
            System.out.println("1. Trier par nom");
            System.out.println("2. Trier par prix croissant");
            System.out.println("3. Trier par prix décroissant");
            System.out.println("4. Trier par quantité croissante");
            System.out.println("5. Trier par quantité décroissante");
            System.out.println("6. Filtrer par catégorie");
            System.out.println("7. Top 5 des produits les plus chers");
            System.out.println("8. Top 5 des produits les moins chers");
            System.out.println("0. Retour au menu principal");
            int choix = lireChoix();
            try {
                switch (choix) {
                    case 1 -> afficherTableau(produitService.listerProduits(), "Produits triés par nom");
                    case 2 -> afficherTableau(produitService.listerProduitsTriesParPrix(true),
                            "Produits triés par prix croissant");
                    case 3 -> afficherTableau(produitService.listerProduitsTriesParPrix(false),
                            "Produits triés par prix décroissant");
                    case 4 -> afficherTableau(produitService.listerProduitsTriesParQuantite(true),
                            "Produits triés par quantité croissante");
                    case 5 -> afficherTableau(produitService.listerProduitsTriesParQuantite(false),
                            "Produits triés par quantité décroissante");
                    case 6 -> {
                        Categorie categorie = demanderCategorie();
                        afficherTableau(produitService.rechercherParCategorie(categorie),
                                "Produits - " + categorie.getLibelle());
                    }
                    case 7 -> afficherTableau(produitService.produitsLesPlusChers(5),
                            "Top 5 des produits les plus chers");
                    case 8 -> afficherTableau(produitService.produitsLesMoinsChers(5),
                            "Top 5 des produits les moins chers");
                    case 0 -> {
                        return;
                    }
                    default -> System.out.println(Ansi.rouge("Choix invalide : saisissez un nombre entre 0 et 8."));
                }
            } catch (DonneeInvalideException e) {
                afficherErreur(e.getMessage());
            }
        }
    }

    private void afficherTableau(List<Produit> produits, String titre) {
        if (produits.isEmpty()) {
            System.out.println();
            System.out.println(Ansi.gris("Aucun produit à afficher."));
            return;
        }
        System.out.println();
        System.out.println(Ansi.titre("--- " + titre + " (" + produits.size() + ") ---"));
        String entete = String.format("%-4s %-25s %-15s %10s %7s %7s %9s",
                "ID", "NOM", "CATEGORIE", "PRIX", "STOCK", "SEUIL", "ETAT");
        System.out.println(Ansi.gras(entete));
        System.out.println(Ansi.gris("-".repeat(entete.length())));
        for (Produit produit : produits) {
            System.out.printf("%-4d %-25s %-15s %10s %7d %7d %s%n",
                    produit.getId(),
                    tronquer(produit.getNom(), 25),
                    tronquer(produit.getCategorie().getLibelle(), 15),
                    formaterMontant(produit.getPrixUnitaire()),
                    produit.getQuantiteStock(),
                    produit.getSeuilAlerte(),
                    formaterEtat(produit));
        }
        System.out.println("Valeur totale du stock : "
                + formaterMontant(stockService.valeurTotaleStock()) + " " + DEVISE);
    }

    private String formaterEtat(Produit produit) {
        String brut = String.format("%-9s", produit.estEnAlerte() ? "ALERTE" : "OK");
        return produit.estEnAlerte() ? Ansi.rouge(brut) : Ansi.vert(brut);
    }

    private void afficherProduit(Produit produit) {
        System.out.println();
        System.out.println("  ID          : " + produit.getId());
        System.out.println("  Nom         : " + produit.getNom());
        System.out.println("  Catégorie   : " + produit.getCategorie().getLibelle());
        System.out.println("  Prix        : " + formaterMontant(produit.getPrixUnitaire()) + " " + DEVISE);
        System.out.println("  Stock       : " + produit.getQuantiteStock()
                + " unité(s) (seuil d'alerte : " + produit.getSeuilAlerte() + ")");
        System.out.println("  État        : " + (produit.estEnAlerte()
                ? Ansi.rouge("ALERTE - stock faible")
                : Ansi.vert("OK")));
        System.out.println("  Description : " + produit.getDescription());
    }

    // ------------------------------------------------------------------
    // 3. Rechercher un produit
    // ------------------------------------------------------------------

    private void rechercherProduit() {
        System.out.println();
        System.out.println(Ansi.titre("--- Recherche d'un produit ---"));
        System.out.println("1. Par identifiant");
        System.out.println("2. Par nom");
        System.out.println("3. Par catégorie");
        int critere = ValidationUtil.lireEntier(lireTexte("Critère de recherche : "), "critère");

        switch (critere) {
            case 1 -> {
                int id = ValidationUtil.lireEntier(lireTexte("Identifiant : "), "identifiant");
                afficherProduit(produitService.rechercherParId(id));
            }
            case 2 -> {
                String motCle = lireTexte("Mot-clé : ");
                afficherTableau(produitService.rechercherParNom(motCle), "Résultat(s) pour « " + motCle + " »");
            }
            case 3 -> {
                Categorie categorie = demanderCategorie();
                afficherTableau(produitService.rechercherParCategorie(categorie),
                        "Résultat(s) - " + categorie.getLibelle());
            }
            default -> throw new DonneeInvalideException("Critère invalide : choisissez 1, 2 ou 3.");
        }
    }

    // ------------------------------------------------------------------
    // 4. Modifier un produit
    // ------------------------------------------------------------------

    private void modifierProduit() {
        System.out.println();
        System.out.println(Ansi.titre("--- Modification d'un produit ---"));
        int id = ValidationUtil.lireEntier(lireTexte("Identifiant du produit à modifier : "), "identifiant");
        Produit produit = produitService.rechercherParId(id);
        afficherProduit(produit);
        System.out.println();
        System.out.println(Ansi.gris("Laissez vide pour conserver la valeur actuelle."));

        String nom = lireTexte("Nouveau nom [" + produit.getNom() + "] : ");
        if (nom.isEmpty()) {
            nom = produit.getNom();
        }

        String saisieCategorie = lireTexte("Nouvelle catégorie [" + produit.getCategorie().getLibelle()
                + "] (numéro ou nom) : ");
        Categorie categorie = saisieCategorie.isEmpty() ? produit.getCategorie() : resoudreCategorie(saisieCategorie);

        String saisiePrix = lireTexte("Nouveau prix [" + formaterMontant(produit.getPrixUnitaire()) + "] : ");
        BigDecimal prix = saisiePrix.isEmpty()
                ? produit.getPrixUnitaire()
                : ValidationUtil.lireMontant(saisiePrix, "prix unitaire");

        String saisieSeuil = lireTexte("Nouveau seuil d'alerte [" + produit.getSeuilAlerte() + "] : ");
        int seuil = saisieSeuil.isEmpty()
                ? produit.getSeuilAlerte()
                : ValidationUtil.lireEntier(saisieSeuil, "seuil d'alerte");

        String saisieStock = lireTexte("Nouvelle quantité en stock [" + produit.getQuantiteStock() + "] : ");
        Integer nouvelleQuantite = saisieStock.isEmpty()
                ? null
                : ValidationUtil.lireEntier(saisieStock, "quantité en stock");

        produitService.modifierProduit(id, nom, categorie, prix, seuil);
        if (nouvelleQuantite != null) {
            stockService.definirQuantite(id, nouvelleQuantite);
        }
        sauvegarder();
        afficherSucces("Produit n° " + id + " mis à jour.");
    }

    // ------------------------------------------------------------------
    // 5. Supprimer un produit
    // ------------------------------------------------------------------

    private void supprimerProduit() {
        System.out.println();
        System.out.println(Ansi.titre("--- Suppression d'un produit ---"));
        int id = ValidationUtil.lireEntier(lireTexte("Identifiant du produit à supprimer : "), "identifiant");
        Produit produit = produitService.rechercherParId(id);
        afficherProduit(produit);

        String reponse = lireTexte("Confirmer la suppression (o/n) ? ");
        if (!reponse.equalsIgnoreCase("o") && !reponse.equalsIgnoreCase("oui")) {
            System.out.println("Suppression annulée.");
            return;
        }
        produitService.supprimerProduit(id);
        sauvegarder();
        afficherSucces("Le produit « " + produit.getNom() + " » a été supprimé.");
    }

    // ------------------------------------------------------------------
    // 6. Effectuer une vente
    // ------------------------------------------------------------------

    private void effectuerVente() {
        System.out.println();
        System.out.println(Ansi.titre("--- Nouvelle vente ---"));
        System.out.println("Saisissez les produits vendus (laisser l'identifiant vide pour terminer).");

        Map<Integer, Integer> panier = new LinkedHashMap<>();
        while (true) {
            String saisieId = lireTexte("Identifiant du produit (vide = terminer) : ");
            if (saisieId.isEmpty()) {
                break;
            }
            int id = ValidationUtil.lireEntier(saisieId, "identifiant");
            Produit produit = produitService.rechercherParId(id);
            System.out.println("  " + produit.getNom() + " - prix " + formaterMontant(produit.getPrixUnitaire())
                    + " " + DEVISE + " - stock " + produit.getQuantiteStock());

            int quantite = ValidationUtil.lireEntier(lireTexte("Quantité vendue : "), "quantité");
            panier.merge(id, quantite, Integer::sum);
            System.out.println(Ansi.gris("  Produit ajouté au panier."));
        }

        if (panier.isEmpty()) {
            System.out.println(Ansi.jaune("Vente annulée : aucun produit sélectionné."));
            return;
        }

        afficherRecapitulatifPanier(panier);
        String confirmation = lireTexte("Confirmer la vente (o/n) ? ");
        if (!confirmation.equalsIgnoreCase("o") && !confirmation.equalsIgnoreCase("oui")) {
            System.out.println(Ansi.jaune("Vente annulée."));
            return;
        }

        Vente vente = venteService.effectuerVente(panier);
        sauvegarder();
        afficherTicket(vente);
    }

    private void afficherRecapitulatifPanier(Map<Integer, Integer> panier) {
        System.out.println();
        System.out.println(Ansi.titre("--- Récapitulatif du panier ---"));
        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<Integer, Integer> entree : panier.entrySet()) {
            Produit produit = produitService.rechercherParId(entree.getKey());
            BigDecimal ligneTotal = produit.getPrixUnitaire()
                    .multiply(BigDecimal.valueOf(entree.getValue()))
                    .setScale(2, RoundingMode.HALF_UP);
            total = total.add(ligneTotal);
            System.out.printf("%-25s x %-4d %12s %s%n",
                    tronquer(produit.getNom(), 25),
                    entree.getValue(),
                    formaterMontant(ligneTotal),
                    DEVISE);
        }
        System.out.println(Ansi.gris("-".repeat(50)));
        System.out.println(Ansi.gras("TOTAL : " + formaterMontant(total.setScale(2, RoundingMode.HALF_UP))
                + " " + DEVISE));
    }

    private void afficherTicket(Vente vente) {
        System.out.println();
        System.out.println(Ansi.titre("--- Ticket de vente n° " + vente.getId() + " ---"));
        System.out.println("Date  : " + vente.getDateFormatee());
        System.out.println(Ansi.gris("-".repeat(50)));
        for (LigneVente ligne : vente.getLignes()) {
            System.out.printf("%-25s x %-4d %12s %s%n",
                    tronquer(ligne.getProduit().getNom(), 25),
                    ligne.getQuantite(),
                    formaterMontant(ligne.getTotal()),
                    DEVISE);
        }
        System.out.println(Ansi.gris("-".repeat(50)));
        System.out.println(Ansi.gras("TOTAL : " + formaterMontant(vente.getTotal()) + " " + DEVISE));
        afficherSucces("Vente enregistrée et stock mis à jour.");
    }

    // ------------------------------------------------------------------
    // 7. Historique des ventes
    // ------------------------------------------------------------------

    private void afficherHistorique() {
        List<Vente> ventes = venteService.getHistorique();
        if (ventes.isEmpty()) {
            System.out.println();
            System.out.println(Ansi.gris("Aucune vente enregistrée pour le moment."));
            return;
        }

        System.out.println();
        System.out.println(Ansi.titre("--- Historique des ventes (" + ventes.size() + ") ---"));
        for (Vente vente : ventes) {
            System.out.println();
            System.out.println("Vente n° " + vente.getId() + " - " + vente.getDateFormatee()
                    + " - " + vente.getNombreLignes() + " ligne(s) - TOTAL : "
                    + formaterMontant(vente.getTotal()) + " " + DEVISE);
            for (LigneVente ligne : vente.getLignes()) {
                System.out.printf("   - %-25s x %-4d = %10s %s%n",
                        tronquer(ligne.getProduit().getNom(), 25),
                        ligne.getQuantite(),
                        formaterMontant(ligne.getTotal()),
                        DEVISE);
            }
        }
        System.out.println();
        System.out.println("Chiffre d'affaires cumulé : "
                + formaterMontant(venteService.chiffreAffaires()) + " " + DEVISE);
    }

    // ------------------------------------------------------------------
    // 8. Alertes de stock
    // ------------------------------------------------------------------

    private void afficherAlertes() {
        List<Produit> ruptures = stockService.produitsEnRupture();
        List<Produit> stocksFaibles = stockService.produitsStockFaible();

        System.out.println();
        if (ruptures.isEmpty() && stocksFaibles.isEmpty()) {
            System.out.println(Ansi.vert("Aucune alerte : tous les stocks sont au-dessus de leur seuil."));
            return;
        }

        if (!ruptures.isEmpty()) {
            System.out.println(Ansi.rouge("--- Ruptures de stock (" + ruptures.size() + ") ---"));
            for (Produit produit : ruptures) {
                System.out.printf("- #%d %-25s : stock 0 / seuil %d -> %s%n",
                        produit.getId(),
                        tronquer(produit.getNom(), 25),
                        produit.getSeuilAlerte(),
                        Ansi.rouge("RUPTURE DE STOCK"));
            }
        }

        if (!stocksFaibles.isEmpty()) {
            System.out.println(Ansi.jaune("--- Stocks faibles (" + stocksFaibles.size() + ") ---"));
            for (Produit produit : stocksFaibles) {
                System.out.printf("- #%d %-25s : stock %d / seuil %d -> %s%n",
                        produit.getId(),
                        tronquer(produit.getNom(), 25),
                        produit.getQuantiteStock(),
                        produit.getSeuilAlerte(),
                        Ansi.jaune("réapprovisionnement conseillé"));
            }
        }
    }

    // ------------------------------------------------------------------
    // 9. Tableau de bord
    // ------------------------------------------------------------------

    private void afficherTableauDeBord() {
        TableauDeBord tableau = statistiqueService.tableauDeBord();

        System.out.println();
        System.out.println(Ansi.titre("--- Tableau de bord ---"));
        System.out.println(Ansi.gris("-".repeat(52)));
        System.out.printf("Produits enregistrés   : %d%n", tableau.nombreProduits());
        System.out.printf("Ventes réalisées       : %d%n", tableau.nombreVentes());
        System.out.printf("Chiffre d'affaires     : %s %s%n", formaterMontant(tableau.chiffreAffaires()), DEVISE);
        System.out.printf("Panier moyen           : %s %s%n", formaterMontant(tableau.panierMoyen()), DEVISE);
        System.out.printf("Quantité totale vendue : %d unité(s)%n", tableau.quantiteVendue());
        System.out.printf("Valeur totale du stock : %s %s%n", formaterMontant(tableau.valeurStock()), DEVISE);
        System.out.printf("Produits en rupture    : %d%n", tableau.produitsEnRupture().size());
        System.out.printf("Stocks faibles         : %d%n", tableau.produitsStockFaible().size());
        System.out.println(Ansi.gris("-".repeat(52)));

        System.out.println();
        System.out.println("Top 5 des produits les plus vendus :");
        if (tableau.topProduits().isEmpty()) {
            System.out.println(Ansi.gris("  (aucune vente enregistrée)"));
        } else {
            int rang = 1;
            for (Map.Entry<String, Integer> entree : tableau.topProduits().entrySet()) {
                System.out.printf("  %d. %s : %d unité(s)%n", rang++, entree.getKey(), entree.getValue());
            }
        }

        if (!tableau.produitsEnRupture().isEmpty()) {
            System.out.println();
            System.out.println(Ansi.rouge("Produits en rupture :"));
            for (Produit produit : tableau.produitsEnRupture()) {
                System.out.println(Ansi.rouge("  - " + produit.getNom()));
            }
        }

        if (!tableau.produitsStockFaible().isEmpty()) {
            System.out.println();
            System.out.println(Ansi.jaune("Produits en stock faible :"));
            for (Produit produit : tableau.produitsStockFaible()) {
                System.out.println(Ansi.jaune("  - " + produit.getNom()
                        + " (" + produit.getQuantiteStock() + "/" + produit.getSeuilAlerte() + ")"));
            }
        }

        System.out.println();
        System.out.println("Chiffre d'affaires par catégorie :");
        Map<Categorie, BigDecimal> parCategorie = statistiqueService.chiffreAffairesParCategorie();
        if (parCategorie.isEmpty()) {
            System.out.println(Ansi.gris("  (aucune vente enregistrée)"));
        } else {
            for (Map.Entry<Categorie, BigDecimal> entree : parCategorie.entrySet()) {
                System.out.printf("  %-15s : %10s %s%n",
                        entree.getKey().getLibelle(),
                        formaterMontant(entree.getValue()),
                        DEVISE);
            }
        }
    }
}
