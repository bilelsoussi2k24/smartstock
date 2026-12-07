# Démonstration de soutenance — 10 étapes

Durée cible : **8 à 10 minutes**. Préparer l'application démarrée et le navigateur sur
`http://localhost:8080/login`.

## Avant de commencer

```bat
mvnw.cmd spring-boot:run
```

Vérifier que MySQL est démarré et que la page de connexion s'affiche.

---

## Étape 1 — Connexion administrateur

1. Ouvrir `http://localhost:8080/login`.
2. Saisir `admin` / `admin123`.
3. Montrer le message de succès et l'arrivée sur le tableau de bord.

**À dire :** authentification Spring Security, mot de passe BCrypt, session et rôles.

## Étape 2 — Tableau de bord

1. Montrer les quatre KPI : produits, ventes, chiffre d'affaires, valeur du stock.
2. Montrer la courbe des 7 derniers jours et les alertes.
3. Cliquer sur une vente récente pour ouvrir le ticket.

**À dire :** toutes les valeurs viennent de la base, aucun chiffre codé en dur.

## Étape 3 — Création d'un produit

1. Ouvrir **Produits** → **Nouveau produit**.
2. Saisir : `The vert 250g`, catégorie `Alimentation`, prix `6.50`, stock `25`, seuil `5`,
   délai `4`, couverture `14`, pack `6`.
3. Enregistrer, puis rechercher le produit dans la liste.

**À dire :** validation serveur (Bean Validation), nom unique, création automatique du mouvement
`STOCK_INITIAL` de 25 unités.

## Étape 4 — Catégorie

1. Ouvrir **Catégories**.
2. Montrer les cartes et le nombre de produits par catégorie.
3. Ouvrir la modification d'une catégorie et rappeler la protection en suppression si des produits
   y sont rattachés.

## Étape 5 — Enregistrement d'une vente

1. Ouvrir **Nouvelle vente**.
2. Ajouter `The vert 250g` × 2 et `Cafe 500g` × 1 au panier.
3. Valider : le ticket s'affiche avec le total.

**À dire :** vérification du stock avant écriture, total en `BigDecimal`, transaction unique.

## Étape 6 — Vérification de la diminution du stock

1. Retourner sur **Produits**.
2. Montrer le stock du thé passé de 25 à 23, avec la barre de disponibilité mise à jour.
3. Ouvrir **Alertes** pour montrer les produits sous le seuil.

## Étape 7 — Journal des mouvements

1. Ouvrir **Mouvements**.
2. Filtrer sur le produit créé.
3. Montrer : `STOCK_INITIAL` (0 → 25), `SALE` (25 → 23), utilisateur, motif, vente liée.
4. Montrer la cohérence : `avant + variation = après`.

**À dire :** chaque écriture du stock passe par `StockMovementService`, dans la même transaction
que l'opération métier. Un échec annule tout.

## Étape 8 — Alerte et entrée de stock

1. Sur **Produits**, repérer `Ampoule LED` (stock sous le seuil).
2. Cliquer sur l'icône **Entrée de stock**.
3. Saisir `12`, motif `Réception fournisseur`, valider.
4. Revenir au journal : un mouvement `PURCHASE` apparaît.

**À dire :** l'entrée de stock est une opération tracée, pas une modification directe en base.

## Étape 9 — Smart Replenishment

1. Ouvrir **Réapprovisionnement**.
2. Montrer les KPI : produits à commander, unités, valeur estimée, ruptures.
3. Sur une ligne, cliquer sur **?** : l'explication affiche CMJ, σ, stock de sécurité, point de
   commande, couverture et cible.
4. Montrer les cinq priorités, puis cliquer sur l'icône **camion** pour réceptionner la commande
   recommandée.
5. Revenir au journal : le mouvement `PURCHASE` correspondant est présent.

**À dire :** moteur algorithmique déterministe, formules de gestion de stock, aucune IA fictive.
Le calcul est testé unitairement (11 tests).

## Étape 10 — Statistiques, tests et sécurité

1. Ouvrir **Statistiques** : CA, panier moyen, top produits, répartition par catégorie.
2. Ouvrir **Utilisateurs** : rôles, activation, réinitialisation de mot de passe.
3. Ouvrir **Paramètres** : fenêtre d'analyse, coefficient z, formules affichées.
4. Se déconnecter, se reconnecter avec `employe` / `employe123`, puis tenter `/categories` :
   accès refusé (403).
5. Terminer par le terminal :

```bat
mvnw.cmd test
```

Annoncer le résultat : **84 tests, 0 échec**.

---

## Questions fréquentes du jury

| Question | Réponse courte |
|---|---|
| Pourquoi deux couches modèle/entité ? | la console garde son modèle simple ; le web utilise JPA, sans collision de noms |
| Où sont les transactions ? | sur les méthodes de service (`@Transactional`) ; une vente = une transaction |
| Comment le stock reste-t-il cohérent ? | tout passe par le journal ; `avant + variation = après` est vérifié |
| Pourquoi Flyway ? | schéma versionné, reproductible, sans perte de données ; baseline sur base existante |
| Pourquoi pas d'IA ? | le moteur est explicable : CMJ, σ, SS, ROP, pack, priorités |
| Que se passe-t-il si la base est vide ? | Flyway crée le schéma, `DataInitializer` ajoute les données de démonstration |
| Comment sont protégés les mots de passe ? | BCrypt, jamais de mot de passe en clair ni dans les logs |
