# AI Stock Assistant

Assistant conversationnel reserve au role **ADMIN**. Il repond en francais ou en
anglais aux questions sur le stock, les ventes et le reapprovisionnement, a
partir des donnees reelles de MySQL. Il est strictement en **lecture seule**.

## 1. Acces

- URL : `http://localhost:8080/assistant`
- Menu lateral : **Assistant IA**
- Securite : `hasRole('ADMIN')` sur le controleur et sur `/assistant/**` dans
  `SecurityConfig`. Un employe est redirige vers `/acces-refuse`, un visiteur vers
  `/login`.

## 2. Fonctionnement

1. La page envoie la question en JSON a `POST /assistant/api/ask` (jeton CSRF).
2. `AIStockAssistantService` normalise la question (minuscules, accents retires)
   et la classe dans une intention par mots-cles. Aucune requete SQL libre n'est
   acceptee : la question n'est jamais interpretee comme du SQL.
3. `StockContextService` lit les donnees via les services existants
   (`ProduitService`, `StatistiqueService`, `ReapprovisionnementService`) et le
   `VenteRepository` pour les periodes bornees.
4. La reponse est un objet structure : titre, texte, tableau, alertes et
   questions de suivi. Le frontend l'affiche sans rechargement de page.

| Intention | Exemples de questions |
|---|---|
| `NOMBRE_PRODUITS` | Combien de produits avons-nous ? / How many products? |
| `RUPTURES` | Quels produits sont en rupture ? / out of stock |
| `SOUS_SEUIL` | Stock inferieur au seuil minimum / low stock |
| `BIENTOT_RUPTURE` | Quels produits risquent une rupture ? / soon |
| `TOP_VENDUS` | Produit le plus vendu / best seller |
| `MOINS_VENDUS` | Produits les moins vendus |
| `VALEUR_STOCK` | Valeur totale du stock / stock value |
| `REAPPRO_URGENT` | Produits a reapprovisionner en urgence |
| `VENTES` | Ventes de la semaine, du jour, sur 30 jours |
| `ROTATION_FAIBLE` | Produits a faible rotation / slow moving |
| `RESUME` | Resume general de l'etat du stock |
| `RECOMMANDATIONS` | Recommandations pour ameliorer la gestion |
| `INCONNU` | Question non reconnue : aide et suggestions |

Les calculs (valeur du stock, panier moyen, quantites vendues, couverture)
reutilisent les formules metier existantes. Aucun chiffre n'est code en dur.

## 3. Mode local (par defaut)

Sans configuration, l'assistant fonctionne entierement en local avec le moteur
de regles. Aucune connexion externe n'est tentee : la reponse porte la source
`LOCAL`.

## 4. Synthese IA optionnelle

Un fournisseur compatible OpenAI peut completer la reponse par 2 a 4 phrases.
Le modele ne calcule rien : il reformule les faits deja calcules. En cas
d'erreur, de quota ou de reponse invalide, l'assistant revient au texte local.

Variables d'environnement (jamais de cle dans Git) :

| Variable | Defaut | Role |
|---|---|---|
| `SMARTSTOCK_AI_ENABLED` | `false` | Active la synthese externe |
| `SMARTSTOCK_AI_API_KEY` | vide | Cle API, lue uniquement par le serveur |
| `SMARTSTOCK_AI_BASE_URL` | `https://api.openai.com/v1` | API compatible (OpenAI, Ollama, LM Studio...) |
| `SMARTSTOCK_AI_MODEL` | `gpt-4o-mini` | Nom du modele |
| `smartstock.ai.timeout-seconds` | `8` | Delai maximal d'appel |

Exemple PowerShell (session courante uniquement) :

```powershell
$env:SMARTSTOCK_AI_ENABLED = "true"
$env:SMARTSTOCK_AI_API_KEY = "<votre cle>"
$env:SMARTSTOCK_AI_MODEL   = "gpt-4o-mini"
java -jar target/smartstock.jar
```

Avec un modele local compatible OpenAI (Ollama) :

```
SMARTSTOCK_AI_ENABLED=true
SMARTSTOCK_AI_BASE_URL=http://localhost:11434/v1
SMARTSTOCK_AI_API_KEY=ollama
SMARTSTOCK_AI_MODEL=llama3.1
```

## 5. Securite et limites

- Lecture seule : aucune ecriture de stock, de vente ou de commande.
- Aucune donnee utilisateur (mot de passe, email) n'est lue ni transmise.
- La cle API reste cote serveur ; elle n'apparait ni dans le HTML ni dans les logs.
- Le texte envoye a un modele externe ne contient que des agregats de stock et de ventes.
- L'assistant indique explicitement quand une donnee est absente au lieu de l'inventer.

## 6. Tests

```bash
./mvnw test -Dtest=AIStockAssistantServiceTest,AIStockSecurityTest
```

- `AIStockAssistantServiceTest` (11 tests) : nombre de produits, ruptures, seuil,
  top ventes, valeur du stock, ventes de la semaine, rotation faible, question
  inconnue, base vide, anglais, fonctionnement sans cle API.
- `AIStockSecurityTest` (5 tests) : acces ADMIN page + API, refus EMPLOYEE,
  redirection du visiteur vers la connexion.
