# SmartStock 360 — Dossier CHALLENGE JAVA 2026

Ce dossier suit les six exigences du challenge et fournit les 18 éléments demandés.
Tout ce qui est décrit ici correspond au code réellement présent dans le dépôt.

---

## 1. Présentation du projet

SmartStock 360 est une application web de gestion de stock pour de petites et moyennes
entreprises. Elle permet de gérer un catalogue, d'enregistrer des ventes, de suivre chaque
mouvement de stock et de recommander automatiquement les quantités à réapprovisionner.

Le projet a d'abord été une application **console** (Java pur, persistance CSV), puis a été
migré vers une application **web** Spring Boot, sans supprimer la version console.

## 2. Problématique

Dans un petit commerce, la gestion du stock est souvent manuelle : cahier, tableur, ou mémoire.
Conséquences :

- ruptures sur les produits qui se vendent le plus ;
- surstock immobilisant la trésorerie ;
- impossibilité d'expliquer une variation de stock ;
- aucune visibilité sur le chiffre d'affaires réel.

## 3. Objectifs

1. Centraliser produits, catégories, ventes et utilisateurs dans une base unique.
2. Tracer **toute** variation de stock avec un motif et un auteur.
3. Alerter sur les ruptures et les stocks faibles.
4. Recommander une quantité de réapprovisionnement **explicable**, à partir des ventes réelles.
5. Fournir une interface web claire, responsive et sécurisée.
6. Rester un projet simple, testé et compréhensible par son développeur.

## 4. Cahier des charges

| Exigence | Réalisation |
|---|---|
| Gérer les produits | CRUD, recherche, filtres, tri, validation |
| Gérer les catégories | CRUD, suppression protégée |
| Enregistrer une vente | panier multi-lignes, contrôle de stock, ticket |
| Consulter l'historique | liste filtrable, aperçu, statut |
| Suivre les mouvements | journal filtrable et paginé, 5 types |
| Détecter les stocks faibles | page alertes + badges |
| Calculer les statistiques | CA, panier moyen, top produits, par jour, par catégorie |
| Recommander les réappro | CMJ, σ, SS, ROP, quantité, 5 priorités, explication |
| Gérer les utilisateurs | ADMIN / EMPLOYEE, BCrypt, activation, mot de passe |
| Base MySQL + migrations | Flyway, 5 migrations versionnées |
| Tests | 84 tests JUnit 5 / Mockito / Spring Boot Test |

## 5. Architecture générale

```
Controller → Service → Repository → Entity → MySQL
```

- **Controller** : reçoit la requête HTTP, valide le formulaire, prépare le modèle Thymeleaf.
- **Service** : contient les règles métier et les frontières transactionnelles.
- **Repository** : accès aux données via Spring Data JPA.
- **Entity** : mapping objet-relationnel Hibernate.
- **DTO** : objets de formulaire ou de projection (`ProduitForm`, `SuggestionReappro`).
- **Security** : authentification, BCrypt, rôles.
- **Exception** : erreurs métier converties en pages lisibles.

Détail et diagrammes : [ARCHITECTURE.md](ARCHITECTURE.md).

## 6. Architecture des packages

| Package | Contenu |
|---|---|
| `com.smartstock` | `SmartStockApplication` |
| `com.smartstock.config` | `SecurityConfig`, `DataInitializer` |
| `com.smartstock.entity` | `Produit`, `Categorie`, `Vente`, `LigneVente`, `User`, `StockMovement`, `AppSettings`, énumérations |
| `com.smartstock.repository` | 6 interfaces Spring Data |
| `com.smartstock.security` | `CustomUserDetailsService` |
| `com.smartstock.exception` | `RegleMetierException`, `RessourceIntrouvableException` |
| `com.smartstock.web.controller` | 13 contrôleurs + `ErreurController` (advice) + `GlobalModelAttributes` |
| `com.smartstock.web.service` | 8 services |
| `com.smartstock.web.dto` | formulaires et projections |
| `com.smartstock.main/model/service/storage/util` | application console conservée |

## 7. Diagramme UML de classes

Voir le diagramme Mermaid complet dans [ARCHITECTURE.md](ARCHITECTURE.md#3-diagramme-de-classes-entités).

Résumé des relations :

- `Categorie 1 — 0..* Produit`
- `Vente 1 — 1..* LigneVente`
- `Produit 1 — 0..* LigneVente`
- `User 1 — 0..* Vente` (vendeur)
- `Produit 1 — 0..* StockMovement`
- `StockMovement 0..1 — 1 User` (auteur, nullable)
- `StockMovement 0..1 — 1 Vente` (origine, nullable)

## 8. Diagramme de cas d'utilisation

Voir [ARCHITECTURE.md](ARCHITECTURE.md#4-diagramme-de-cas-dutilisation).

Acteurs :

- **ADMIN** : accès complet (catalogue, catégories, ventes, historique, alertes, statistiques,
  mouvements, réapprovisionnement, utilisateurs, paramètres, retours).
- **EMPLOYEE** : consultation des produits, alertes, statistiques, historique et enregistrement
  des ventes.

## 9. Diagramme de séquence d'une vente

Voir [ARCHITECTURE.md](ARCHITECTURE.md#5-séquence--enregistrement-dune-vente).

Résumé : le contrôleur transmet les lignes au service ; le service agrège le panier, vérifie tous
les stocks, décrémente, enregistre la vente, puis journalise un mouvement `SALE` par ligne — le
tout dans une seule transaction.

## 10. Explication des principales classes

### `Produit` (entité)

Représente une référence du catalogue. Contient le stock courant, le seuil d'alerte et trois
paramètres de réapprovisionnement : `leadTimeDays` (délai fournisseur), `coverageDays`
(couverture visée), `packSize` (conditionnement). `isEnAlerte()` et `isEnRupture()` sont des
méthodes métier simples qui évitent de dupliquer la condition dans les templates.

### `Vente` et `LigneVente`

`Vente` porte la date, le vendeur, le total et le statut (`PAYEE` / `RETOURNEE`). `LigneVente`
fige le prix unitaire au moment de la vente : modifier le prix du produit plus tard ne change pas
l'historique.

### `StockMovement`

Trace une variation : type, quantité, stock avant, stock après, date, motif, utilisateur et vente
éventuelle. `getVariation()` renvoie une valeur signée (+ entrée, − sortie).

### `ReapprovisionnementService`

Cœur du projet : calcule pour chaque produit la consommation moyenne, l'écart-type, le stock de
sécurité, le point de commande, la couverture, la quantité recommandée et la priorité.

### `StockMovementService`

Point d'entrée unique de l'écriture du journal. Vérifie la cohérence du mouvement et récupère
l'utilisateur connecté.

### `UtilisateurService`

Gère les comptes : création, rôle, activation, réinitialisation. Hache les mots de passe et
protège le dernier administrateur.

## 11. Explication des méthodes importantes (code ligne par ligne)

### 11.1 Agrégation du panier — `VenteService.enregistrer`

```java
Map<Long, Integer> panier = new LinkedHashMap<>();
for (int i = 0; i < produitIds.size(); i++) {
    Long id = produitIds.get(i);                       // identifiant envoyé par le formulaire
    if (id == null) {
        continue;                                      // ligne vide ignorée
    }
    Integer quantite = (quantites != null && quantites.size() > i) ? quantites.get(i) : null;
    if (quantite == null || quantite <= 0) {
        throw new RegleMetierException("La quantite doit etre superieure a 0 pour chaque produit.");
    }
    panier.merge(id, quantite, Integer::sum);          // même produit = quantités additionnées
}
```

- `LinkedHashMap` : conserve l'ordre de saisie et associe un produit à sa quantité.
- `merge(..., Integer::sum)` : si le produit est déjà présent, la quantité s'additionne.
- L'exception est levée **avant** toute modification : la vente est refusée proprement.

### 11.2 Vérification puis application — `VenteService.enregistrer`

```java
Map<Produit, Integer> lignes = new LinkedHashMap<>();
for (Map.Entry<Long, Integer> entree : panier.entrySet()) {
    Produit produit = produits.findById(entree.getKey())
            .orElseThrow(() -> new RessourceIntrouvableException("Produit introuvable..."));
    if (produit.getQuantiteStock() < entree.getValue()) {
        throw new RegleMetierException("Stock insuffisant pour « " + produit.getNom() + " » ...");
    }
    lignes.put(produit, entree.getValue());
}
```

Deux passes : on vérifie **tout** d'abord, on modifie ensuite. Une erreur sur la deuxième ligne
n'a donc rien écrit.

### 11.3 Journalisation — `StockMovementService.enregistrer`

```java
int variation = type.isEntree() ? quantite : -quantite;
if (quantiteAvant + variation != quantiteApres) {
    throw new RegleMetierException("Mouvement incoherent : ...");
}
StockMovement mouvement = new StockMovement(produit, type, quantite, quantiteAvant,
        quantiteApres, motif, utilisateurCourant(), vente);
return mouvements.save(mouvement);
```

- Le sens vient du type, pas du signe de la quantité.
- L'égalité `avant + variation = après` est vérifiée : un bug de calcul est détecté immédiatement.
- `utilisateurCourant()` lit `SecurityContextHolder` ; hors requête (tests), il vaut `null`.

### 11.4 Calcul de la recommandation — `ReapprovisionnementService.calculer`

```java
double total = 0;
for (int v : historique) { total += v; }
double cmj = total / periode;                       // consommation moyenne journalière

double variance = 0;
for (int v : historique) {
    double ecart = v - cmj;
    variance += ecart * ecart;
}
variance /= (periode - 1);                          // écart-type d'échantillon
double sigma = Math.sqrt(variance);

int stockSecurite = (int) Math.ceil(z * sigma * Math.sqrt(delai));
int pointCommande = (int) Math.ceil(cmj * delai + stockSecurite);
double cible = cmj * (delai + couverture) + stockSecurite;

int manque = (int) Math.ceil(cible - stock);
int quantite = manque <= 0 ? 0 : arrondirAuConditionnement(manque, pack);
```

Chaque ligne correspond exactement à une formule documentée dans l'interface et dans les tests.

## 12. Collections et structures de données

| Structure | Où | Pourquoi |
|---|---|---|
| `List<Produit>` | catalogue, réponses des repositories | ordre d'affichage, parcours simple |
| `ArrayList` | construction des listes de produits | ajout séquentiel |
| `LinkedHashMap<Long, Integer>` | panier de vente | ordre de saisie + fusion des doublons |
| `LinkedHashMap<Produit, Integer>` | lignes vérifiées | clé objet, ordre conservé |
| `Map<Long, int[]>` | ventes par produit et par jour | matrice jour/produit en mémoire |
| `HashMap` | index des ventes par produit | accès O(1) |
| `EnumMap` | (variante) répartition par priorité | clé enum, itération ordonnée |
| `Stream` | statistiques, filtres, tris | code déclaratif et lisible |
| `Set` / `HashSet` | **non utilisé** | aucun besoin d'unicité non ordonnée ; l'ajouter serait artificiel |

## 13. Exceptions

Deux exceptions métier :

- `RegleMetierException` : règle violée (stock insuffisant, doublon, dernier admin...).
  Le contrôleur l'attrape pour afficher un message dans la page.
- `RessourceIntrouvableException` : identifiant inconnu → page 404.

`ErreurController` (`@ControllerAdvice`) transforme exceptions et accès refusés en page lisible
(`error.html`), avec le statut HTTP correct. Les erreurs inattendues sont journalisées côté serveur,
sans exposer de trace technique à l'utilisateur.

## 14. Transactions

- Les méthodes d'écriture des services sont `@Transactional`.
- Une vente, un retour, une entrée de stock et leurs mouvements forment **une seule transaction** :
  si un mouvement échoue, le stock et la vente sont annulés.
- Les services de lecture sont `@Transactional(readOnly = true)`.
- Hibernate utilise le flush automatique avant les requêtes ; les entités sont gérées dans la même
  session, ce qui évite les écritures partielles.

## 15. Moteur Smart Replenishment

### Formules

| Étape | Formule |
|---|---|
| Consommation moyenne journalière | `CMJ = quantité vendue / nombre de jours` |
| Écart-type | `σ = √( Σ(v_j − CMJ)² / (n − 1) )` |
| Stock de sécurité | `SS = ⌈z × σ × √LT⌉` |
| Point de commande | `ROP = ⌈CMJ × LT + SS⌉` |
| Cible | `CMJ × (LT + couverture) + SS` |
| Quantité | `max(0, ⌈cible − stock⌉)` arrondie au pack supérieur |

### Exemple vérifiable

Produit vendu **60 unités sur 30 jours** (2 u/j, demande constante donc σ = 0),
délai **5 j**, couverture **10 j**, stock **3**, pack **4** :

- CMJ = 60 / 30 = **2**
- SS = 0
- ROP = 2 × 5 + 0 = **10**
- Cible = 2 × (5 + 10) = **30**
- Manque = 30 − 3 = **27** → arrondi pack 4 → **28**
- Priorité : stock 3 ≤ ROP 10 → **HIGH**

### Cinq priorités

| Priorité | Règle |
|---|---|
| CRITICAL | stock = 0 |
| HIGH | 0 < stock ≤ point de commande |
| MEDIUM | couverture < délai + 7 jours |
| LOW | sous le seuil d'alerte, ou couverture < délai + couverture visée |
| NORMAL | aucun besoin identifié |

### Hypothèses et limites

- demande supposée stationnaire sur la période d'analyse ;
- stock de sécurité calculé avec une distribution normale de la demande ;
- délai fournisseur supposé fixe ;
- les ventes perdues pendant une rupture ne sont pas observées (biais de sous-estimation) ;
- les ventes retournées sont exclues de l'historique.

## 16. Présentation des tests

**84 tests, 0 échec** (mesuré avec `mvnw.cmd test`).

| Suite | Nombre | Ce qui est vérifié |
|---|---|---|
| `CsvStorageTest` | 8 | persistance console |
| `ProduitServiceTest` | 21 | catalogue console |
| `VenteServiceTest` | 20 | ventes console |
| `SmartStockWebIntegrationTest` | 7 | services web, stock, suppression |
| `StockMovementIntegrationTest` | 9 | SALE, PURCHASE, ADJUSTMENT, RETURN, rollback, cohérence |
| `ReapprovisionnementServiceTest` | 11 | CMJ, σ, SS, ROP, arrondis, 5 priorités, explication |
| `FlywayMigrationTest` | 3 | 5 migrations, colonnes, paramètres |
| `UtilisateurServiceTest` | 5 | BCrypt, doublons, dernier admin |

Les tests d'intégration utilisent H2 en mode MySQL et les **mêmes migrations** que la production.

## 17. Limites du projet

1. Pas de gestion multi-entrepôts ni de multi-dépôts.
2. Pas de fournisseurs ni de bons de commande : le réapprovisionnement propose une quantité,
   la réception est un simple mouvement `PURCHASE`.
3. Retour uniquement **intégral** (pas de retour ligne par ligne).
4. Pas de facturation PDF ni d'export comptable.
5. Le journal est filtré en mémoire : suffisant pour un petit catalogue, à paginer en SQL au-delà.
6. Pas d'API REST publique ni d'application mobile.
7. Mots de passe de démonstration à changer avant toute utilisation réelle.

## 18. Perspectives d'amélioration

1. Fournisseurs, bons de commande et réceptions partielles.
2. Retours partiels et avoirs.
3. Prévisions de demande (moyenne mobile, lissage exponentiel) avec comparaison des méthodes.
4. Multi-entrepôts et transferts.
5. Export CSV/PDF et tableau de bord imprimable.
6. Audit trail complet (qui a modifié quoi, quand).
7. API REST + client mobile.
8. Pagination SQL du journal et index de recherche full-text.
