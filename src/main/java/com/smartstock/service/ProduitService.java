package com.smartstock.service;

import com.smartstock.exception.DonneeInvalideException;
import com.smartstock.exception.ProduitIntrouvableException;
import com.smartstock.model.Categorie;
import com.smartstock.model.Produit;
import com.smartstock.util.ValidationUtil;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Service de gestion du catalogue des produits (CRUD + recherches).
 *
 * <p>Les produits sont stockés dans une {@link LinkedHashMap} : l'accès par
 * identifiant est immédiat et l'ordre d'insertion est conservé. Les
 * identifiants sont attribués automatiquement par le service.</p>
 *
 * <p>بالدارجة: هذي الكلاسة هي «مسؤول المنتجات». تزيد، تعرض، تلوّج،
 * تبدّل وتحذف. كل منتج يعطيه identifiant جديد وحدو، والمنتجات
 * محفوظة في Map سهلة اللوجان بالـ id.</p>
 */
public class ProduitService {

    private final Map<Integer, Produit> produits = new LinkedHashMap<>();
    private int prochainId = 1;

    /**
     * Enregistre un nouveau produit et lui attribue un identifiant.
     *
     * @param produit produit à enregistrer (son identifiant est ignoré)
     * @return le produit réellement enregistré, avec son identifiant
     * @throws DonneeInvalideException si le produit est null ou si son nom est déjà utilisé
     */
    public Produit ajouterProduit(Produit produit) {
        if (produit == null) {
            throw new DonneeInvalideException("Le produit à ajouter est obligatoire.");
        }
        verifierNomDisponible(produit.getNom(), null);

        Produit enregistre = new Produit(
                prochainId++,
                produit.getNom(),
                produit.getCategorie(),
                produit.getPrixUnitaire(),
                produit.getQuantiteStock(),
                produit.getSeuilAlerte());

        produits.put(enregistre.getId(), enregistre);
        return enregistre;
    }

    /**
     * @return tous les produits, triés par nom (insensible à la casse)
     */
    public List<Produit> listerProduits() {
        return produits.values().stream()
                .sorted(Comparator.comparing(Produit::getNom, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /**
     * Recherche un produit par son identifiant.
     *
     * @throws ProduitIntrouvableException si aucun produit ne porte cet identifiant
     */
    public Produit rechercherParId(int id) {
        Produit produit = produits.get(id);
        if (produit == null) {
            throw new ProduitIntrouvableException(id);
        }
        return produit;
    }

    /**
     * Recherche les produits dont le nom contient le mot-clé donné.
     *
     * @throws DonneeInvalideException si le mot-clé est vide
     */
    public List<Produit> rechercherParNom(String motCle) {
        String recherche = ValidationUtil.validerTexte(motCle, "mot-clé").toLowerCase(Locale.FRENCH);
        return listerProduits().stream()
                .filter(produit -> produit.getNom().toLowerCase(Locale.FRENCH).contains(recherche))
                .toList();
    }

    /**
     * @return les produits de la catégorie demandée, triés par nom
     */
    public List<Produit> rechercherParCategorie(Categorie categorie) {
        if (categorie == null) {
            throw new DonneeInvalideException("La catégorie de recherche est obligatoire.");
        }
        return listerProduits().stream()
                .filter(produit -> produit.getCategorie() == categorie)
                .toList();
    }

    /**
     * Met à jour les informations d'un produit (la quantité se modifie via
     * {@link StockService}).
     *
     * @throws ProduitIntrouvableException si le produit n'existe pas
     * @throws DonneeInvalideException     si une valeur est invalide ou si le nom est déjà pris
     */
    public Produit modifierProduit(int id, String nom, Categorie categorie,
                                   BigDecimal prixUnitaire, int seuilAlerte) {
        Produit produit = rechercherParId(id);
        String nomValide = ValidationUtil.validerTexte(nom, "nom");
        verifierNomDisponible(nomValide, produit);

        produit.setNom(nomValide);
        produit.setCategorie(categorie);
        produit.setPrixUnitaire(prixUnitaire);
        produit.setSeuilAlerte(seuilAlerte);
        return produit;
    }

    /**
     * Supprime un produit du catalogue.
     *
     * @throws ProduitIntrouvableException si le produit n'existe pas
     */
    public void supprimerProduit(int id) {
        rechercherParId(id);
        produits.remove(id);
    }

    /**
     * @return les produits triés par prix unitaire (croissant ou décroissant)
     */
    public List<Produit> listerProduitsTriesParPrix(boolean croissant) {
        Comparator<Produit> comparateur = Comparator.comparing(Produit::getPrixUnitaire);
        return listerProduits().stream()
                .sorted(croissant ? comparateur : comparateur.reversed())
                .toList();
    }

    /**
     * @return les produits triés par quantité en stock (croissant ou décroissant)
     */
    public List<Produit> listerProduitsTriesParQuantite(boolean croissant) {
        Comparator<Produit> comparateur = Comparator.comparingInt(Produit::getQuantiteStock);
        return listerProduits().stream()
                .sorted(croissant ? comparateur : comparateur.reversed())
                .toList();
    }

    /**
     * @param limite nombre maximum de produits à renvoyer
     * @return les produits les plus chers, du plus cher au moins cher
     */
    public List<Produit> produitsLesPlusChers(int limite) {
        return listerProduitsTriesParPrix(false).stream()
                .limit(Math.max(0, limite))
                .toList();
    }

    /**
     * @param limite nombre maximum de produits à renvoyer
     * @return les produits les moins chers, du moins cher au plus cher
     */
    public List<Produit> produitsLesMoinsChers(int limite) {
        return listerProduitsTriesParPrix(true).stream()
                .limit(Math.max(0, limite))
                .toList();
    }

    /**
     * Réinsère un produit chargé depuis une sauvegarde en conservant son
     * identifiant, puis décale la numérotation automatique si nécessaire.
     *
     * @throws DonneeInvalideException si l'identifiant est invalide, déjà utilisé
     *                                 ou si le nom est déjà pris
     */
    public Produit restaurerProduit(int id, String nom, Categorie categorie,
                                    BigDecimal prixUnitaire, int quantiteStock, int seuilAlerte) {
        if (id <= 0) {
            throw new DonneeInvalideException("L'identifiant d'un produit restauré doit être positif.");
        }
        if (produits.containsKey(id)) {
            throw new DonneeInvalideException("Un produit avec l'identifiant " + id + " existe déjà.");
        }
        Produit produit = new Produit(id, nom, categorie, prixUnitaire, quantiteStock, seuilAlerte);
        verifierNomDisponible(produit.getNom(), null);

        produits.put(id, produit);
        prochainId = Math.max(prochainId, id + 1);
        return produit;
    }

    public int nombreProduits() {
        return produits.size();
    }

    private void verifierNomDisponible(String nom, Produit produitIgnore) {
        String recherche = nom.trim().toLowerCase(Locale.FRENCH);
        boolean dejaUtilise = produits.values().stream()
                .anyMatch(produit -> produit != produitIgnore
                        && produit.getNom().toLowerCase(Locale.FRENCH).equals(recherche));
        if (dejaUtilise) {
            throw new DonneeInvalideException("Un produit nommé « " + nom.trim() + " » existe déjà.");
        }
    }
}
