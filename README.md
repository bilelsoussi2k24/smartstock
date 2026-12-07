# SmartStock — Application console de gestion de stock (v2)

**CHALLENGE JAVA 2026** · Java 17 · Maven · JUnit 5 · Interface en français

SmartStock est une application console de gestion de stock destinée à une petite
entreprise commerciale. Elle gère les produits, les catégories, les quantités,
les ventes, l'historique, les alertes de stock faible, les statistiques, et
**sauvegarde automatiquement ses données dans des fichiers CSV locaux**.

> **Nouveautés de la version 2**
> - Persistance locale automatique (chargement au démarrage, sauvegarde après chaque modification)
> - Tris et filtres du catalogue (prix, quantité, catégorie, top 5)
> - Tableau de bord complet (CA, panier moyen, valeur du stock, ruptures, stocks faibles, top 5)
> - Export CSV dans un dossier choisi
> - Couleurs ANSI avec repli automatique sans couleurs
> - Récapitulatif du panier et confirmation avant validation d'une vente
> - Suite de tests portée à **49 tests** (dont une suite dédiée à la persistance)

---

## 1. Fonctionnalités

| N° | Fonctionnalité | Description |
|----|----------------|-------------|
| 1 | Ajouter un produit | Nom, catégorie, prix, quantité initiale, seuil d'alerte |
| 2 | Afficher / trier les produits | Tableau encadré, tri par nom/prix/quantité, filtre par catégorie, top 5 chers et moins chers |
| 3 | Rechercher un produit | Par identifiant, par nom (partiel) ou par catégorie |
| 4 | Modifier un produit | Nom, catégorie, prix, seuil et quantité en stock (inventaire) |
| 5 | Supprimer un produit | Avec confirmation ; l'historique des ventes reste lisible |
| 6 | Effectuer une vente | Panier multi-produits, contrôle du stock, récapitulatif, confirmation, ticket détaillé |
| 7 | Historique des ventes | Date, lignes, total par vente, chiffre d'affaires cumulé |
| 8 | Alertes de stock | Ruptures (stock 0) séparées des stocks faibles |
| 9 | Tableau de bord | CA, panier moyen, quantité vendue, valeur du stock, alertes, top 5, CA par catégorie |
| 10 | Sauvegarder et exporter | Sauvegarde immédiate + export CSV dans un dossier au choix |
| 0 | Quitter | Sauvegarde finale puis fermeture propre |

Toutes les fonctionnalités sont opérationnelles et couvertes par les tests.

---

## 2. Couleurs ANSI

L'interface utilise des couleurs (titres cyan, succès vert, alertes jaunes,
erreurs et ruptures rouges). Elles s'activent uniquement si le terminal semble
les supporter ; sinon le texte est affiché brut, sans aucun code bizarre.

| Option | Effet |
|--------|-------|
| *(aucune)* | Détection automatique (Windows Terminal, Git Bash, Linux, macOS…) |
| `--couleur` / `--color` | Force les couleurs |
| `--sans-couleur` / `--no-color` | Désactive les couleurs |
| `NO_COLOR=1` (variable d'environnement) | Désactive les couleurs |

```bash
java -jar target/smartstock.jar --sans-couleur
java -jar target/smartstock.jar --couleur
```

---

## 3. Persistance locale (v2)

Aucune base de données, aucun serveur : deux fichiers CSV suffisent.

- **Emplacement** : dossier `data/` du répertoire de lancement (créé automatiquement).
- **Sauvegarde** : après chaque ajout, modification, suppression ou vente, et à la fermeture.
- **Chargement** : automatique au démarrage, avec un message de confirmation.
- **Écriture sûre** : fichier temporaire `.tmp` puis remplacement atomique — une
  coupure pendant l'écriture ne laisse pas un CSV à moitié écrit.
- **Robustesse** : un fichier absent n'est pas une erreur (démarrage à vide) ; une
  ligne corrompue est ignorée avec un avertissement, les autres sont chargées ;
  une erreur d'E/S affiche un message mais ne ferme pas l'application.

### Format `data/produits.csv`

```
id;nom;categorie;prixUnitaire;quantiteStock;seuilAlerte
1;Café;ALIMENTATION;8.50;17;5
```

### Format `data/ventes.csv`

Une ligne par produit vendu, regroupées par `idVente`. Le nom, la catégorie et le
prix sont recopiés : l'historique reste exact même si le produit change ou est supprimé.

```
idVente;date;idProduit;nomProduit;categorie;prixUnitaire;quantite
1;2026-12-07T01:14:46.987;1;Café;ALIMENTATION;8.50;3
1;2026-12-07T01:14:46.987;2;Sucre;ALIMENTATION;1.50;2
```

- Séparateur `;`, encodage UTF-8.
- Un champ contenant `;`, `"` ou un saut de ligne est entouré de guillemets (guillemets internes doublés).
- Les identifiants sont conservés au rechargement, et la numérotation reprend au-dessus du plus grand.

### Export CSV (option 10)

L'option 10 sauvegarde puis demande un dossier d'export (par défaut `export/`) et y
écrit `produits.csv` et `ventes.csv`, sans toucher au dossier de travail.

Pour repartir de zéro : supprimer le dossier `data/`.

---

## 4. Architecture

```
SmartStock/
├── pom.xml
├── README.md
└── src/
    ├── main/java/com/smartstock/
    │   ├── main/Main.java                  → menu, couleurs, saisies, affichages
    │   ├── model/
    │   │   ├── Article.java                → classe abstraite (héritage)
    │   │   ├── Produit.java                → extends Article
    │   │   ├── Categorie.java              → énumération des catégories
    │   │   ├── Vente.java                  → vente + lignes + total calculé
    │   │   ├── LigneVente.java             → ligne immuable (prix figé)
    │   │   └── TableauDeBord.java          → record immuable des indicateurs
    │   ├── service/
    │   │   ├── ProduitService.java         → CRUD + recherches + tris + tops
    │   │   ├── StockService.java           → entrées/sorties, ruptures, stocks faibles
    │   │   ├── VenteService.java           → ventes atomiques, historique, restauration
    │   │   └── StatistiqueService.java     → agrégats, classements, tableau de bord
    │   ├── storage/CsvStorage.java         → chargement, sauvegarde, export CSV
    │   ├── exception/
    │   │   ├── DonneeInvalideException.java
    │   │   ├── ProduitIntrouvableException.java
    │   │   ├── StockInsuffisantException.java
    │   │   └── StockageException.java      → erreurs de lecture/écriture
    │   └── util/
    │       ├── ValidationUtil.java         → validation et lecture des saisies
    │       ├── CsvUtil.java                → échappement/découpage CSV
    │       └── Ansi.java                   → couleurs ANSI et détection du terminal
    └── test/java/com/smartstock/
        ├── ProduitServiceTest.java         → 21 tests
        ├── VenteServiceTest.java           → 20 tests
        └── CsvStorageTest.java             → 8 tests
```

**Séparation des responsabilités** : `Main` ne fait que l'affichage et la saisie,
les `service` contiennent les règles métier, `storage` la persistance, les `model`
portent les données, `util` et `exception` sont transverses.

---

## 5. Prérequis

- **JDK 17 ou supérieur** (`java -version`)
- **Maven 3.9+** (`mvn -v`) — ou un IDE (IntelliJ IDEA, Eclipse, VS Code) avec Maven intégré

> Le **Maven Wrapper** est fourni : si Maven n'est pas installé, utilisez `./mvnw`
> (Git Bash, macOS, Linux) ou `mvnw.cmd` (cmd, PowerShell). Il télécharge
> automatiquement Maven 3.9.9 au premier lancement.

---

## 6. Compilation, tests et exécution

```bash
# Compiler et lancer les 49 tests JUnit 5
./mvnw clean test

# Construire le jar exécutable (relance aussi les tests)
./mvnw clean package

# Lancer l'application
java -jar target/smartstock.jar
```

Sans Maven installé : remplacez `./mvnw` par `mvnw.cmd` sous cmd / PowerShell.

Alternative sans jar : `./mvnw exec:java`. Dans un IDE : exécuter
`com.smartstock.main.Main`.

---

## 7. Scénario de démonstration (2 minutes)

```
1 → Ajouter un produit
    Nom : Café              Catégorie : 1 (Alimentation)
    Prix : 8,5              Quantité : 20       Seuil : 5
1 → Ajouter un produit : Sucre / 1 / 1,5 / 10 / 2

2 → 2  Trier par prix croissant      (Sucre puis Café, valeur du stock 185,00 DT)
2 → 0  Retour

6 → Effectuer une vente
    1 puis 3   (3 cafés)
    2 puis 2   (2 sucres)
    vide       (terminer)
    → récapitulatif : TOTAL 28,50 DT → confirmer avec o
    → ticket n° 1

9 → Tableau de bord      (CA 28,50 DT, panier moyen 28,50 DT, top 5)
8 → Alertes              (aucune)
7 → Historique           (vente n° 1 détaillée)

10 → Sauvegarder et exporter   (dossier vide = export/)
4  → Modifier le produit 1 : quantité 2 → il passe en ALERTE
8  → Alertes             (Café : stock 2 / seuil 5)

0 → Quitter   (sauvegarde finale)
```

Relancer l'application : elle affiche « Données chargées : 2 produit(s), 1 vente(s) ».
Les fichiers `data/produits.csv`, `data/ventes.csv` et `export/` sont créés.

Règles métier vérifiées : prix strictement positif, quantités positives ou nulles,
nom unique (insensible à la casse), vente refusée si stock insuffisant, vente
**atomique** (aucun stock modifié si une ligne échoue).

---

## 8. Tests JUnit 5 — 49 tests, 0 échec

| Suite | Tests | Contenu |
|-------|-------|---------|
| `ProduitServiceTest` | 21 | identifiants, doublons, validations, recherches, tri par nom, modification, suppression, seuil, **tris prix/quantité**, **tops chers/moins chers**, **restauration d'identifiant** |
| `VenteServiceTest` | 20 | stock, total multi-produits, historique, prix figé, stock insuffisant, produit inconnu, quantités invalides, panier vide, atomicité, alertes, statistiques, **tableau de bord**, **ruptures/stocks faibles**, **restauration de vente**, **cas limites sans vente**, **limite du classement** |
| `CsvStorageTest` | 8 | aller-retour complet, dossier absent, ligne corrompue, création du dossier, reprise de numérotation, vente d'un produit supprimé, export, échappement CSV |

Résultat : **Tests run: 49, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS**.

### Vérifier chaque fonctionnalité à la main

| Fonctionnalité | Test JUnit correspondant | Vérification console |
|----------------|--------------------------|----------------------|
| Ajout + identifiants | `ajouterProduit_attribueDesIdentifiantsCroissants` | menu 1, ajouter 2 produits → IDs 1 puis 2 |
| Doublons / validations | `ajouterProduit_refuseUnNomDejaUtilise`, `ajouterProduit_refuseUnPrixNegatif` | réutiliser un nom, saisir un prix `-1` → `[ERREUR]` |
| Recherche | `rechercherParNom_ignoreLaCasse`, `rechercherParCategorie_filtreLesProduits` | menu 3, rechercher `CAFÉ` |
| Tris | `listerProduitsTriesParPrix_respecteLesDeuxOrdres`, `listerProduitsTriesParQuantite_respecteLesDeuxOrdres` | menu 2 → options 2 à 5 |
| Filtre catégorie | `rechercherParCategorie_filtreLesProduits` | menu 2 → option 6 |
| Top 5 | `produitsLesPlusChersEtMoinsChers_respectentLaLimite` | menu 2 → options 7 et 8 |
| Vente multi-produits | `effectuerVente_calculeLeTotal` | menu 6, panier 2 produits → total correct |
| Vente atomique | `effectuerVente_estAtomique` | demander 50 unités d'un produit à stock 10 → refus, stocks intacts |
| Confirmation panier | *(scénario console)* | menu 6 → récapitulatif → répondre `n` puis `o` |
| Ruptures / stocks faibles | `tableauDeBord_separeRupturesEtStocksFaibles` | mettre un stock à 0 et un autre sous le seuil, menu 8 |
| Tableau de bord | `tableauDeBord_regroupeLesIndicateurs` | menu 9 après une vente |
| Historique + CA | `effectuerVente_enregistreDansLHistorique` | menu 7 |
| Sauvegarde/chargement | `sauvegarderPuisCharger_restaureLesDonnees` | quitter puis relancer → message de chargement |
| Fichier absent | `charger_dossierAbsent_retourneUnRapportVide` | supprimer `data/` puis relancer |
| Ligne corrompue | `charger_lignesCorrompues_sontIgnoreesAvecAvertissement` | ajouter une ligne invalide dans `data/produits.csv` puis relancer |
| Export CSV | `exporter_ecritLesFichiersDansLeDossierChoisi` | menu 10 → vérifier `export/produits.csv` et `export/ventes.csv` |
| Couleurs | *(scénario console)* | lancer avec `--couleur`, puis `--sans-couleur` |

---

## 9. Notions de POO mises en œuvre

- **Encapsulation** : attributs `private`, getters/setters validants, listes non modifiables.
- **Constructeurs** : surchargés (`Produit`, `LigneVente`, `Vente`) et privé dans les classes utilitaires.
- **Héritage** : `Produit extends Article` (classe abstraite).
- **Polymorphisme** : `getDescription()` redéfinie, `toString()`/`equals()` surchargés.
- **Abstraction** : `Article`, services et `CsvStorage` cachent les détails.
- **Records** : `TableauDeBord`, `CsvStorage.RapportChargement` (données immuables).
- **Interfaces fonctionnelles & Streams** : `filter`, `map`, `reduce`, `sorted`, `Comparator`, références de méthodes.
- **Collections** : `LinkedHashMap`, `List`, `Map`, `TreeMap`.
- **Exceptions personnalisées** : quatre exceptions métier non vérifiées.
- **Immutabilité** : `LigneVente` (`final`) avec prix figé au moment de la vente.
- **BigDecimal** : calculs monétaires exacts, arrondi `HALF_UP` à 2 décimales.
- **Injection de dépendances** : services et stockage reçus par constructeur.
- **I/O moderne (java.nio)** : `Files.readAllLines`, `Files.write`, `Files.move` atomique.
- **Try-with-resources** : fermeture du `Scanner`.
- **Javadoc** : documentation de chaque classe et méthode.

---

## 10. الشرح بالدارجة التونسية

**الهدف:** برنامج Console يخدم في محل تجاري صغير: نزيدو منتجات، نبيعو،
نتابعو الكميات، ونشوفو الأرباح والتنبيهات — وكل شيء يتحفظ وحدو.

- **Article**: الكلاسة الأم فيها الاسم، السعر، الكمية وأقل كمية قبل التنبيه.
- **Produit**: يرث من `Article` ويزيد الصنف (catégorie).
- **LigneVente**: سطر في الفاتورة، نحفظو فيه السعر وقت البيع باش التاريخ ما يتبدلش.
- **Vente**: الفاتورة كاملة، ليستة المنتجات محمية والمبلغ يتحسب وحدو.
- **ProduitService**: مسؤول على المنتجات + الترتيب (السعر، الكمية) + top 5.
- **StockService**: الكميات، Ruptures (stock = 0) وStocks faibles (stock ≤ seuil).
- **VenteService**: البيع «يا الكل يا لا شيء»: يتأكد من كل السطور قبل ما يبدل أي كمية.
- **StatistiqueService**: يحسب الأرقام ويجمعهم في **TableauDeBord**.
- **CsvStorage**: يحفظ ويقرا `data/produits.csv` و`data/ventes.csv`. يكتب في ملف
  مؤقت ثم يبدلو، باش كان يقطع الضو ما يفسدش الملف. كان فما سطر خايب يتجاوزو
  ويحذر، وكان الملف ما موجودش يبدا فارغ.
- **Ansi**: الألوان تظهر كان كان الـ terminal يقبلهم، وإلا النص يبقى عادي.
- **الـ exceptions**: `DonneeInvalideException` للبيانات الغالطة،
  `ProduitIntrouvableException` كي المنتج ما موجودش،
  `StockInsuffisantException` كي الكمية أكبر من المخزون،
  `StockageException` كي فشل الحفظ ولا القراءة.

**نصيحة للـ soutenance:** ابدأ بالـ menu، ورّي عملية بيع كاملة (panier + confirmation)،
ثم التنبيهات، ثم لوحة القيادة، ثم أقفل البرنامج وأعد تشغيله باش تثبت الـ persistance،
وفسّر كيفاش `Main` ما يحسبش شيء بنفسه بل يطلب من الـ services، وكيفاش الحفظ
في ملف مؤقت ثم `Files.move` باش ما يفسدش الملف.

---

## 11. Pistes d'amélioration (hors périmètre du rendu)

- Gestion de plusieurs entrepôts et des fournisseurs.
- Authentification des utilisateurs et rôles (caissier / gérant).
- Export PDF des factures et des rapports.
- Migration vers SQLite via JDBC si le volume de données augmente.
