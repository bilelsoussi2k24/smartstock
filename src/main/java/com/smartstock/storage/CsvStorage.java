package com.smartstock.storage;

import com.smartstock.exception.StockageException;
import com.smartstock.model.Categorie;
import com.smartstock.model.LigneVente;
import com.smartstock.model.Produit;
import com.smartstock.model.Vente;
import com.smartstock.service.ProduitService;
import com.smartstock.service.VenteService;
import com.smartstock.util.CsvUtil;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sauvegarde et chargement des données de SmartStock dans deux fichiers CSV.
 *
 * <p>Fichiers créés dans le dossier de sauvegarde (par défaut {@code data/}) :</p>
 * <ul>
 *   <li>{@code produits.csv} : un produit par ligne ;</li>
 *   <li>{@code ventes.csv} : une ligne de vente par ligne (regroupées par n° de vente).</li>
 * </ul>
 *
 * <p>L'écriture se fait dans un fichier temporaire puis remplacement atomique :
 * une coupure pendant la sauvegarde ne laisse pas un CSV à moitié écrit.
 * Au chargement, un fichier absent n'est pas une erreur (démarrage à vide) et
 * une ligne corrompue est ignorée avec un avertissement, sans bloquer le reste.</p>
 *
 * <p>بالدارجة: كل ما نزيدو ولا نبيعو، نحفظو في ملفين CSV. نكتبو في ملف
 * مؤقت ثم نبدلو، باش كان يقطع الضو ما يفسدش الملف. وقت التشغيل، كان
 * الملف ما موجودش نبداو فارغين، وكان فما سطر خايب نتجاوزوه ونحذرو.</p>
 */
public class CsvStorage {

    public static final String FICHIER_PRODUITS = "produits.csv";
    public static final String FICHIER_VENTES = "ventes.csv";

    private static final String ENTETE_PRODUITS = "id;nom;categorie;prixUnitaire;quantiteStock;seuilAlerte";
    private static final String ENTETE_VENTES = "idVente;date;idProduit;nomProduit;categorie;prixUnitaire;quantite";

    private final Path dossier;

    public CsvStorage(Path dossier) {
        if (dossier == null) {
            throw new IllegalArgumentException("Le dossier de sauvegarde est obligatoire.");
        }
        this.dossier = dossier.toAbsolutePath();
    }

    public Path getDossier() {
        return dossier;
    }

    /**
     * Charge les produits puis les ventes depuis le dossier de sauvegarde.
     *
     * @return un rapport avec le nombre d'éléments chargés et les avertissements
     * @throws StockageException si un fichier existe mais ne peut pas être lu
     */
    public RapportChargement charger(ProduitService produitService, VenteService venteService) {
        if (produitService == null || venteService == null) {
            throw new IllegalArgumentException("Les services de chargement sont obligatoires.");
        }
        List<String> avertissements = new ArrayList<>();
        int nombreProduits = chargerProduits(produitService, avertissements);
        int nombreVentes = chargerVentes(venteService, avertissements);
        return new RapportChargement(nombreProduits, nombreVentes, avertissements);
    }

    /**
     * Écrit les deux fichiers CSV (produits et ventes).
     *
     * @throws StockageException si le dossier ou un fichier ne peut pas être écrit
     */
    public void sauvegarder(ProduitService produitService, VenteService venteService) {
        if (produitService == null || venteService == null) {
            throw new IllegalArgumentException("Les services de sauvegarde sont obligatoires.");
        }
        try {
            Files.createDirectories(dossier);
            ecrireAtomique(dossier.resolve(FICHIER_PRODUITS), lignesProduits(produitService));
            ecrireAtomique(dossier.resolve(FICHIER_VENTES), lignesVentes(venteService));
        } catch (IOException e) {
            throw new StockageException("Impossible d'écrire les fichiers de sauvegarde dans « "
                    + dossier + " » : " + e.getMessage(), e);
        }
    }

    /**
     * Exporte les deux fichiers CSV dans un dossier choisi, sans modifier le
     * dossier de travail : utile pour remettre une copie ou archiver le stock.
     *
     * @throws StockageException si le dossier d'export ne peut pas être écrit
     */
    public void exporter(Path destination, ProduitService produitService, VenteService venteService) {
        if (destination == null || produitService == null || venteService == null) {
            throw new IllegalArgumentException("Le dossier d'export et les services sont obligatoires.");
        }
        Path cible = destination.toAbsolutePath();
        try {
            Files.createDirectories(cible);
            ecrireAtomique(cible.resolve(FICHIER_PRODUITS), lignesProduits(produitService));
            ecrireAtomique(cible.resolve(FICHIER_VENTES), lignesVentes(venteService));
        } catch (IOException e) {
            throw new StockageException("Impossible d'exporter les fichiers CSV dans « "
                    + cible + " » : " + e.getMessage(), e);
        }
    }

    // ------------------------------------------------------------------
    // Chargement
    // ------------------------------------------------------------------

    private int chargerProduits(ProduitService produitService, List<String> avertissements) {
        Path fichier = dossier.resolve(FICHIER_PRODUITS);
        List<String> lignes = lireLignes(fichier);
        int compteur = 0;

        for (int i = 0; i < lignes.size(); i++) {
            String ligne = lignes.get(i);
            if (ligne.isBlank() || (i == 0 && ligne.startsWith("id"))) {
                continue;
            }
            try {
                List<String> champs = CsvUtil.decouper(ligne);
                if (champs.size() != 6) {
                    throw new IllegalArgumentException("6 colonnes attendues, " + champs.size() + " trouvées");
                }
                int id = Integer.parseInt(champs.get(0).trim());
                String nom = champs.get(1);
                Categorie categorie = Categorie.depuis(champs.get(2));
                BigDecimal prix = new BigDecimal(champs.get(3).trim());
                int stock = Integer.parseInt(champs.get(4).trim());
                int seuil = Integer.parseInt(champs.get(5).trim());

                produitService.restaurerProduit(id, nom, categorie, prix, stock, seuil);
                compteur++;
            } catch (RuntimeException e) {
                avertissements.add("produits.csv, ligne " + (i + 1) + " ignorée : " + e.getMessage());
            }
        }
        return compteur;
    }

    private int chargerVentes(VenteService venteService, List<String> avertissements) {
        Path fichier = dossier.resolve(FICHIER_VENTES);
        List<String> lignes = lireLignes(fichier);
        Map<Integer, Vente> ventes = new LinkedHashMap<>();
        Map<Integer, LocalDateTime> dates = new HashMap<>();

        for (int i = 0; i < lignes.size(); i++) {
            String ligne = lignes.get(i);
            if (ligne.isBlank() || (i == 0 && ligne.startsWith("idVente"))) {
                continue;
            }
            try {
                List<String> champs = CsvUtil.decouper(ligne);
                if (champs.size() != 7) {
                    throw new IllegalArgumentException("7 colonnes attendues, " + champs.size() + " trouvées");
                }
                int idVente = Integer.parseInt(champs.get(0).trim());
                LocalDateTime date = LocalDateTime.parse(champs.get(1).trim());
                int idProduit = Integer.parseInt(champs.get(2).trim());
                String nomProduit = champs.get(3);
                Categorie categorie = Categorie.depuis(champs.get(4));
                BigDecimal prix = new BigDecimal(champs.get(5).trim());
                int quantite = Integer.parseInt(champs.get(6).trim());

                Vente vente = ventes.get(idVente);
                if (vente == null) {
                    vente = new Vente(idVente, date);
                    ventes.put(idVente, vente);
                    dates.put(idVente, date);
                }
                // Le produit est reconstitué en « photo » : l'historique reste
                // lisible même si le produit a été supprimé du catalogue.
                Produit produit = new Produit(idProduit, nomProduit, categorie, prix, 0, 0);
                vente.ajouterLigne(new LigneVente(produit, quantite, prix));
            } catch (RuntimeException e) {
                avertissements.add("ventes.csv, ligne " + (i + 1) + " ignorée : " + e.getMessage());
            }
        }

        int compteur = 0;
        for (Vente vente : ventes.values()) {
            try {
                venteService.restaurerVente(vente);
                compteur++;
            } catch (RuntimeException e) {
                avertissements.add("Vente n° " + vente.getId() + " ignorée : " + e.getMessage());
            }
        }
        return compteur;
    }

    private List<String> lireLignes(Path fichier) {
        if (!Files.exists(fichier)) {
            return List.of();
        }
        try {
            return Files.readAllLines(fichier, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new StockageException("Impossible de lire « " + fichier + " » : " + e.getMessage(), e);
        }
    }

    // ------------------------------------------------------------------
    // Sauvegarde
    // ------------------------------------------------------------------

    private List<String> lignesProduits(ProduitService produitService) {
        List<String> lignes = new ArrayList<>();
        lignes.add(ENTETE_PRODUITS);
        for (Produit produit : produitService.listerProduits()) {
            lignes.add(CsvUtil.formaterLigne(List.of(
                    String.valueOf(produit.getId()),
                    produit.getNom(),
                    produit.getCategorie().name(),
                    produit.getPrixUnitaire().toPlainString(),
                    String.valueOf(produit.getQuantiteStock()),
                    String.valueOf(produit.getSeuilAlerte()))));
        }
        return lignes;
    }

    private List<String> lignesVentes(VenteService venteService) {
        List<String> lignes = new ArrayList<>();
        lignes.add(ENTETE_VENTES);
        for (Vente vente : venteService.getHistorique()) {
            for (LigneVente ligne : vente.getLignes()) {
                lignes.add(CsvUtil.formaterLigne(List.of(
                        String.valueOf(vente.getId()),
                        vente.getDate().toString(),
                        String.valueOf(ligne.getProduit().getId()),
                        ligne.getProduit().getNom(),
                        ligne.getProduit().getCategorie().name(),
                        ligne.getPrixUnitaire().toPlainString(),
                        String.valueOf(ligne.getQuantite()))));
            }
        }
        return lignes;
    }

    private void ecrireAtomique(Path cible, List<String> lignes) throws IOException {
        Path temporaire = cible.resolveSibling(cible.getFileName() + ".tmp");
        Files.write(temporaire, lignes, StandardCharsets.UTF_8);
        try {
            Files.move(temporaire, cible,
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temporaire, cible, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /**
     * Résultat du chargement : nombres d'éléments restaurés et problèmes rencontrés.
     */
    public record RapportChargement(int nombreProduits, int nombreVentes, List<String> avertissements) {

        public RapportChargement {
            avertissements = List.copyOf(avertissements);
        }

        public boolean aucuneDonnee() {
            return nombreProduits == 0 && nombreVentes == 0;
        }
    }
}
