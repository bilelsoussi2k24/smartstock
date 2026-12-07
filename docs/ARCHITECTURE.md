# Architecture de SmartStock 360

## 1. Vue d'ensemble

L'application suit une architecture en couches classique Spring Boot :

```
Navigateur
   │  HTTP (Thymeleaf, formulaires, CSRF)
   ▼
Controller (com.smartstock.web.controller)
   │  DTO / Model
   ▼
Service (com.smartstock.web.service)  ── règles métier, transactions
   │
   ▼
Repository (com.smartstock.repository)  ── Spring Data JPA
   │
   ▼
Entity (com.smartstock.entity)  ── Hibernate
   │
   ▼
MySQL 8  ◀── Flyway (db/migration)
```

Transversal : `security` (authentification + rôles), `config` (sécurité, données de démonstration),
`exception` (erreurs métier), `web.dto` (formulaires et projections), templates Thymeleaf et
ressources statiques.

```mermaid
flowchart LR
    B[Navigateur] --> C[Controllers]
    C --> S[Services]
    S --> R[Repositories]
    R --> E[Entities JPA]
    E --> DB[(MySQL 8)]
    F[Flyway] --> DB
    C --> T[Templates Thymeleaf]
    SEC[Spring Security] --> C
    S --> EX[Exceptions métier]
    EX --> EH[ErreurController]
```

## 2. Packages

| Package | Rôle |
|---|---|
| `com.smartstock` | classe de démarrage `SmartStockApplication` |
| `config` | `SecurityConfig` (chaîne de filtres, BCrypt), `DataInitializer` (jeu de démonstration) |
| `entity` | modèle persistant : produits, catégories, ventes, utilisateurs, mouvements, paramètres |
| `repository` | interfaces Spring Data JPA |
| `security` | `CustomUserDetailsService` : chargement d'un compte pour Spring Security |
| `exception` | `RegleMetierException` (règle violée), `RessourceIntrouvableException` (404) |
| `web.controller` | 12 contrôleurs HTTP + `GlobalModelAttributes` |
| `web.service` | 8 services métier transactionnels |
| `web.dto` | `ProduitForm`, `CategorieForm`, `SuggestionReappro`, etc. |
| `main`, `model`, `service`, `storage`, `util` | application console v2 conservée |

## 3. Diagramme de classes (entités)

```mermaid
classDiagram
    class Categorie {
        Long id
        String nom
        String description
    }
    class Produit {
        Long id
        String nom
        BigDecimal prixUnitaire
        int quantiteStock
        int seuilAlerte
        int leadTimeDays
        int coverageDays
        int packSize
        LocalDateTime dateCreation
        +isEnAlerte() boolean
        +getValeurStock() BigDecimal
    }
    class Vente {
        Long id
        LocalDateTime date
        BigDecimal total
        StatutVente statut
        +ajouterLigne(LigneVente)
        +getNombreArticles() int
    }
    class LigneVente {
        Long id
        int quantite
        BigDecimal prixUnitaire
        +getTotal() BigDecimal
    }
    class User {
        Long id
        String username
        String password
        String fullName
        Role role
        boolean enabled
        +isAdmin() boolean
    }
    class StockMovement {
        Long id
        MovementType type
        int quantite
        int quantiteAvant
        int quantiteApres
        LocalDateTime date
        String motif
        +getVariation() int
    }
    class AppSettings {
        Long id
        int analysisDays
        BigDecimal serviceLevelZ
        int defaultLeadTimeDays
        int defaultCoverageDays
    }
    class Role {
        <<enumeration>>
        ADMIN
        EMPLOYEE
    }
    class MovementType {
        <<enumeration>>
        STOCK_INITIAL
        PURCHASE
        SALE
        ADJUSTMENT
        RETURN
    }
    class StatutVente {
        <<enumeration>>
        PAYEE
        RETOURNEE
    }
    class PrioriteReappro {
        <<enumeration>>
        CRITICAL
        HIGH
        MEDIUM
        LOW
        NORMAL
    }

    Categorie "1" --> "0..*" Produit
    Produit "1" --> "0..*" LigneVente
    Vente "1" --> "1..*" LigneVente
    User "1" --> "0..*" Vente : vendeur
    Produit "1" --> "0..*" StockMovement
    User "0..1" --> "0..*" StockMovement : auteur
    Vente "0..1" --> "0..*" StockMovement : origine
    StockMovement ..> MovementType
    Vente ..> StatutVente
    User ..> Role
```

## 4. Diagramme de cas d'utilisation

```mermaid
flowchart LR
    A([ADMIN])
    E([EMPLOYEE])

    A --> UC1[Gérer le catalogue]
    A --> UC2[Gérer les catégories]
    A --> UC3[Enregistrer une vente]
    A --> UC4[Consulter l'historique]
    A --> UC5[Consulter les alertes]
    A --> UC6[Consulter les statistiques]
    A --> UC7[Consulter le journal des mouvements]
    A --> UC8[Utiliser Smart Replenishment]
    A --> UC9[Gérer les utilisateurs]
    A --> UC10[Régler les paramètres]
    A --> UC11[Recevoir une commande]
    A --> UC12[Retourner une vente]

    E --> UC3
    E --> UC4
    E --> UC5
    E --> UC6

    UC1 --> UC11
    UC8 --> UC11
    UC3 --> UC7
    UC11 --> UC7
    UC12 --> UC7
    UC1 --> UC7
```

## 5. Séquence : enregistrement d'une vente

```mermaid
sequenceDiagram
    actor U as Utilisateur
    participant C as VenteController
    participant S as VenteService
    participant P as ProduitRepository
    participant V as VenteRepository
    participant M as StockMovementService

    U->>C: POST /ventes (produitId[], quantite[])
    C->>S: enregistrer(ids, quantites, username)
    S->>S: agréger le panier (LinkedHashMap)
    loop chaque produit
        S->>P: findById(id)
        P-->>S: Produit
        S->>S: vérifier stock >= quantité
    end
    Note over S: si une vérification échoue,<br/>RegleMetierException et rollback
    loop chaque ligne
        S->>S: stock -= quantité
        S->>P: save(produit)
    end
    S->>V: save(vente)
    V-->>S: vente avec id
    loop chaque ligne
        S->>M: enregistrer(produit, SALE, qté, avant, après, "Vente #id")
        M-->>S: mouvement enregistré
    end
    S-->>C: vente
    C-->>U: 302 /ventes/{id} + message de succès
```

## 6. Séquence : retour d'une vente

```mermaid
sequenceDiagram
    actor A as ADMIN
    participant C as VenteController
    participant S as VenteService
    participant M as StockMovementService

    A->>C: POST /ventes/{id}/retour
    C->>S: retourner(id)
    S->>S: vérifier statut != RETOURNEE
    loop chaque ligne
        S->>S: stock += quantité
        S->>M: enregistrer(produit, RETURN, qté, avant, après)
    end
    S->>S: statut = RETOURNEE
    S-->>C: vente
    C-->>A: 302 /ventes/{id}
```

## 7. Classes et méthodes importantes

### `VenteService.enregistrer`

1. **Agrégation du panier** : un `LinkedHashMap<Long, Integer>` fusionne les lignes envoyées par le
   formulaire (deux fois le même produit = une seule ligne, quantités additionnées). L'ordre
   d'insertion est conservé.
2. **Vérification complète** avant toute écriture : stock suffisant pour chaque produit.
3. **Application** : décrément du stock, construction des lignes, calcul du total en `BigDecimal`.
4. **Journalisation** : après l'enregistrement de la vente (clé étrangère `vente_id`), un mouvement
   `SALE` est créé pour chaque ligne avec le stock avant et après.

Toute l'opération est `@Transactional` : une exception annule le stock, la vente et les mouvements.

### `StockMovementService.enregistrer`

- Refuse une quantité négative ou un stock final négatif.
- Vérifie `quantiteAvant + variation == quantiteApres` ; sinon `RegleMetierException`.
- Récupère l'utilisateur connecté via `SecurityContextHolder` (ou `null` hors requête HTTP).
- Persiste le mouvement dans la transaction de l'appelant.

### `ReapprovisionnementService.calculer`

1. CMJ = total vendu / nombre de jours (jours sans vente inclus).
2. σ = écart-type d'échantillon des ventes journalières.
3. SS = ⌈z × σ × √LT⌉.
4. ROP = ⌈CMJ × LT + SS⌉.
5. Cible = CMJ × (LT + couverture) + SS.
6. Quantité = max(0, ⌈cible − stock⌉), arrondie au pack supérieur.
7. Priorité selon cinq règles explicites, puis texte d'explication.

### `ProduitService`

- `ajouter` : crée le produit et, si le stock initial est supérieur à 0, un mouvement
  `STOCK_INITIAL`.
- `modifier` : toute variation de stock manuelle devient un `ADJUSTMENT`.
- `entreeStock` : ajoute la quantité et journalise un `PURCHASE`.
- `supprimer` : refuse si le produit apparaît dans une vente **ou** possède des mouvements.

### `UtilisateurService`

- Hache systématiquement les mots de passe (BCrypt).
- Interdit la suppression du dernier administrateur actif et l'auto-désactivation.

## 8. Décisions d'architecture

| Décision | Justification |
|---|---|
| Console conservée dans des packages séparés | éviter les collisions (`model.Produit` vs `entity.Produit`) et montrer la progression |
| Entités JPA distinctes du modèle console | la console utilise des objets métier simples et du CSV |
| Flyway avec baseline 1 | adopter les migrations sur une base déjà remplie sans perte de données |
| `ddl-auto=none` | le schéma n'est plus modifié implicitement par Hibernate |
| Journal des mouvements dans la même transaction | garantir que stock et historique restent cohérents |
| Calculs de réapprovisionnement en Java | formules lisibles, testables, indépendantes du SGBD |
| Filtrage en mémoire pour le journal | volume d'un petit commerce, code plus simple qu'une Specification |
