# SmartStock 360

**Application web de gestion et d'optimisation des stocks** — projet **CHALLENGE JAVA 2026**.

SmartStock 360 est ne d'une application Java console (v2, toujours presente dans le depot) puis a ete
progressivement transforme en application web Spring Boot : catalogue, categories, caisse,
historique, alertes, statistiques, journal des mouvements de stock, gestion des utilisateurs et
moteur de recommandation de reapprovisionnement.

> Philosophie du projet : *un projet simple parfaitement compris vaut mieux qu'un projet complexe
> que l'on ne sait pas expliquer.* Chaque fonctionnalite est donc lisible, testee et documentee.

---

## 1. Fonctionnalites

| Domaine | Fonctionnalites |
|---|---|
| Catalogue | Produits (nom, categorie, prix, stock, seuil), recherche, filtres, tri, modales de creation/edition, entree de stock |
| Categories | Creation, modification, suppression protegee (produits rattaches) |
| Ventes | Caisse (panier multi-lignes), controle de stock, ticket imprimable, retour integral d'une vente |
| Historique | Toutes les ventes, filtre par dates, apercu rapide, statut (payee / retournee) |
| Journal de stock | Chaque variation tracee : type, quantite, stock avant/apres, date, utilisateur, motif, vente liee |
| Alertes | Ruptures et stocks sous le seuil |
| Statistiques | Chiffre d'affaires, panier moyen, ventes par jour, top produits, repartition par categorie |
| Smart Replenishment | CMJ, ecart-type, stock de securite, point de commande, quantite recommandee arrondie au pack, 5 priorites, explication de chaque recommandation |
| Assistant IA | Chat ADMIN en francais/anglais : ruptures, seuils, valeur du stock, top ventes, rotation, ventes de la semaine, resume et recommandations. Moteur local a base de regles, synthese externe optionnelle, lecture seule |
| Utilisateurs | Comptes ADMIN / EMPLOYEE, roles, activation, reinitialisation de mot de passe (BCrypt) |
| Parametres | Fenetre d'analyse, coefficient z, delais et couverture par defaut du moteur |
| Securite | Authentification Spring Security, BCrypt, routes protegees, CSRF, validation serveur |

Cinq types de mouvements : `STOCK_INITIAL`, `PURCHASE`, `SALE`, `ADJUSTMENT`, `RETURN`.

---

## 2. Technologies

- **Java 17**, **Spring Boot 3.5**
- Spring Web, Spring Data JPA, Hibernate, Spring Security, Bean Validation
- **Thymeleaf** + HTML5 / CSS3 / JavaScript, Bootstrap 5, Chart.js (fichiers servis localement)
- **MySQL 8** en production, **H2** (mode MySQL) pour les tests
- **Flyway** pour les migrations versionnees
- **JUnit 5**, Mockito, Spring Boot Test
- **Maven** (`mvnw` / `mvnw.cmd` fournis)

---

## 3. Demarrage rapide (Windows 11)

Prerequis : **JDK 17**, **MySQL 8** demarre.

```bash
# 1. Base et utilisateur applicatif (une seule fois, avec le compte root MySQL)
mysql -u root -p < database/setup_mysql.sql

# 2. Lancement
mvnw.cmd spring-boot:run
```

L'application est disponible sur **http://localhost:8080**.

Les migrations Flyway creent ou completent le schema au demarrage, sans supprimer les donnees.
Au premier lancement sur une base vide, des donnees de demonstration sont creees.

### Comptes de demonstration

| Identifiant | Mot de passe | Role |
|---|---|---|
| `admin` | `admin123` | ADMIN |
| `employe` | `employe123` | EMPLOYEE |

> Ces comptes sont crees uniquement si la table `users` est vide. Changez les mots de passe
> avant toute utilisation reelle.

Guide detaille : [docs/GUIDE-INSTALLATION-WINDOWS.md](docs/GUIDE-INSTALLATION-WINDOWS.md)

---

## 4. Base de donnees et migrations

```
src/main/resources/db/migration/
├── V1__schema_initial.sql                  users, categories, products, sales, sale_items
├── V2__stock_movements.sql                 journal des mouvements
├── V3__produits_et_parametres_reappro.sql  lead_time_days, coverage_days, pack_size, app_settings
├── V4__statut_vente.sql                    sales.statut (PAYEE / RETOURNEE)
└── V5__reprise_stock_initial.sql           mouvement STOCK_INITIAL pour le stock existant
```

- `spring.jpa.hibernate.ddl-auto=none` : Hibernate ne modifie plus le schema.
- Sur une base existante, Flyway est **baseline a la version 1** puis applique V2 a V5 :
  aucune donnee n'est supprimee.
- Sur une base vierge, les cinq migrations sont jouees dans l'ordre.
- Les tests executent les **memes migrations** sur H2 (mode MySQL), ce qui verifie leur portabilite.

---

## 5. Tests

```bash
mvnw.cmd test        # Windows
./mvnw test          # Git Bash / Linux / macOS
```

Dernier resultat mesure : **84 tests, 0 echec** (49 tests console + 35 tests web).

| Suite | Tests | Contenu |
|---|---|---|
| `CsvStorageTest` | 8 | persistance CSV de la version console |
| `ProduitServiceTest` | 21 | catalogue, stock, alertes (console) |
| `VenteServiceTest` | 20 | ventes, statistiques (console) |
| `SmartStockWebIntegrationTest` | 7 | services web + JPA |
| `StockMovementIntegrationTest` | 9 | mouvements, retours, rollback, coherence |
| `ReapprovisionnementServiceTest` | 11 | CMJ, sigma, SS, ROP, arrondis, 5 priorites |
| `FlywayMigrationTest` | 3 | migrations et structures |
| `UtilisateurServiceTest` | 5 | BCrypt, doublons, dernier admin |

---

## 6. Structure du projet

```
src/main/java/com/smartstock/
├── SmartStockApplication.java
├── config/        DataInitializer, SecurityConfig
├── entity/        Produit, Categorie, Vente, LigneVente, User, Role,
│                  StockMovement, MovementType, StatutVente, AppSettings, PrioriteReappro
├── repository/    ProduitRepository, CategorieRepository, VenteRepository,
│                  UserRepository, StockMovementRepository, AppSettingsRepository
├── security/      CustomUserDetailsService
├── exception/     RegleMetierException, RessourceIntrouvableException
├── web/
│   ├── controller/ 13 controleurs (Dashboard, Produit, Categorie, Vente, Historique,
│   │               Alerte, Statistique, StockMovement, Reapprovisionnement,
│   │               Utilisateur, Parametres, Auth, PageErreur)
│   │               + ErreurController (advice) et GlobalModelAttributes
│   ├── dto/        ProduitForm, CategorieForm, ProduitVendu, PointJour, SuggestionReappro
│   └── service/    ProduitService, CategorieService, VenteService, StatistiqueService,
│                   StockMovementService, ReapprovisionnementService,
│                   AppSettingsService, UtilisateurService
├── main/ model/ service/ storage/ util/   version console (v2, conservee)
└── resources/
    ├── templates/  login, dashboard, products, product-form, categories, categorie-form,
    │               sales, sale-detail, history, alerts, statistics, movements,
    │               replenishment, users, settings, error (+ fragments/layout)
    ├── static/     css/app.css, js/app.js, bootstrap, bootstrap-icons, chart.js
    └── db/migration/
```

---

## 7. Documentation pedagogique

- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — architecture, packages, diagrammes UML (classes,
  cas d'utilisation, sequence d'une vente), classes et methodes importantes.
- [docs/CHALLENGE-JAVA-2026.md](docs/CHALLENGE-JAVA-2026.md) — les six exigences du challenge :
  problematique, architecture, code ligne par ligne, collections, exceptions et tests, limites.
- [docs/DEMO-10-ETAPES.md](docs/DEMO-10-ETAPES.md) — scenario de soutenance en 10 etapes.
- [docs/GUIDE-INSTALLATION-WINDOWS.md](docs/GUIDE-INSTALLATION-WINDOWS.md) — installation et depannage.
- [docs/ASSISTANT-IA.md](docs/ASSISTANT-IA.md) — AI Stock Assistant : architecture, intentions reconnues,
  mode local, configuration d'une API externe et securite.

---

## 8. Version console (v2)

Les packages `com.smartstock.main`, `model`, `service`, `storage`, `util` contiennent l'application
console d'origine (menus, persistance CSV, 49 tests dedies). Elle est conservee intacte pour montrer
la progression console → web et reste executable via `com.smartstock.main.Main`.
