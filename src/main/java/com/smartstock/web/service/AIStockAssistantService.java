package com.smartstock.web.service;

import com.smartstock.entity.PrioriteReappro;
import com.smartstock.entity.Produit;
import com.smartstock.web.dto.AIStockResponse;
import com.smartstock.web.dto.ProduitVendu;
import com.smartstock.web.dto.SuggestionReappro;
import com.smartstock.web.service.ai.AIStockNarrativeProvider;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.Normalizer;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Assistant de stock en langage naturel (francais / anglais).
 *
 * <p>Fonctionnement : la question est normalisee (minuscules, accents retires)
 * puis classee dans une intention. Chaque intention interroge
 * {@link StockContextService}, qui lit les vraies donnees MySQL via les services
 * existants. Les reponses sont donc toujours calculees, jamais inventees.</p>
 *
 * <p>L'assistant est en <b>lecture seule</b> : il ne modifie ni le stock, ni les
 * ventes. Une synthese facultative peut etre ajoutee par un modele externe
 * configure par variables d'environnement, sans jamais remplacer les faits.</p>
 */
@Service
public class AIStockAssistantService {

    /** Questions proposees dans l'interface. */
    public static final List<String> SUGGESTIONS = List.of(
            "Analyser mon stock",
            "Produits en rupture",
            "Produits à réapprovisionner",
            "Top 5 des produits vendus",
            "Résumé des ventes",
            "Quels produits ont une faible rotation ?");

    private static final int TOP = 5;
    private static final int PERIODE_ANALYSE = 30;

    private final StockContextService contexte;
    private final AIStockNarrativeProvider narrateur;

    public AIStockAssistantService(StockContextService contexte, AIStockNarrativeProvider narrateur) {
        this.contexte = contexte;
        this.narrateur = narrateur;
    }

    /** Point d'entree : question libre -> reponse structuree. */
    public AIStockResponse repondre(String questionBrute) {
        String question = questionBrute == null ? "" : questionBrute.trim();
        if (question.isEmpty()) {
            return inconnu();
        }
        AIStockResponse reponse = router(normaliser(question));
        return avecNarration(question, reponse);
    }

    /** Normalise la question : minuscules, accents et ponctuation retires. */
    String normaliser(String texte) {
        String sansAccents = Normalizer.normalize(texte, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return sansAccents.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim();
    }

    private boolean contient(String question, String... mots) {
        for (String mot : mots) {
            if (question.contains(mot)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Ordre important : les intentions les plus precises sont testees avant les
     * intentions generiques (ex. « bientot en rupture » avant « rupture »).
     */
    private AIStockResponse router(String q) {
        if (contient(q, "rotation", "turnover", "slow moving")) {
            return rotationFaible();
        }
        if (contient(q, "bientot", "soon", "risque", "couverture", "critique")) {
            return bientotRupture();
        }
        if (contient(q, "rupture", "out of stock", "stock zero", "stock 0")) {
            return ruptures();
        }
        if (contient(q, "seuil", "low stock", "stock faible", "below minimum", "sous le minimum")) {
            return sousSeuil();
        }
        if (contient(q, "recommand", "conseil", "advice", "ameliorer", "improve", "optimiser")) {
            return recommandations();
        }
        if (contient(q, "resume", "summary", "etat du stock", "overview", "vue d ensemble", "situation")) {
            return resume();
        }
        if (contient(q, "semaine", "week")) {
            return ventesPeriode(depuisLundi(), "cette semaine");
        }
        if (contient(q, "aujourd", "today")) {
            return ventesPeriode(1, "aujourd'hui");
        }
        if (contient(q, "plus vendu", "best sell", "best-selling", "top ", "plus grande quantite",
                "most sold", "meilleur vente")) {
            return topVendus();
        }
        if (contient(q, "moins vendu", "least sold", "worst", "plus faible quantite")) {
            return moinsVendus();
        }
        if (contient(q, "valeur", "value", "capital", "combien vaut", "worth")) {
            return valeurStock();
        }
        if (contient(q, "reappro", "replenish", "commander", "urgent")) {
            return reapproUrgent();
        }
        if (contient(q, "combien de produit", "nombre de produit", "how many product", "produits avons")) {
            return nombreProduits();
        }
        if (contient(q, "vente", "sale")) {
            return ventesPeriode(PERIODE_ANALYSE, "sur les " + PERIODE_ANALYSE + " derniers jours");
        }
        return inconnu();
    }

    private long depuisLundi() {
        LocalDate aujourdhui = LocalDate.now();
        LocalDate lundi = aujourdhui.with(DayOfWeek.MONDAY);
        return Math.max(1, ChronoUnit.DAYS.between(lundi, aujourdhui) + 1);
    }

    // ------------------------------------------------------------------
    // Intentions
    // ------------------------------------------------------------------

    private AIStockResponse nombreProduits() {
        long total = contexte.nombreProduits();
        List<StockContextService.LigneCategorie> categories = contexte.parCategorie();
        List<List<String>> lignes = new ArrayList<>();
        for (StockContextService.LigneCategorie categorie : categories) {
            lignes.add(List.of(categorie.nom(), String.valueOf(categorie.produits()), montant(categorie.valeur())));
        }
        String texte = total == 0
                ? "La base ne contient encore aucun produit. Ajoutez un produit pour commencer l'analyse."
                : String.format(Locale.FRENCH,
                "La base contient %d produit(s) reparti(s) sur %d categorie(s), pour une valeur totale de %s. "
                        + "%d produit(s) sont en rupture et %d sous le seuil d'alerte.",
                total, categories.size(), montant(contexte.valeurStock()),
                contexte.ruptures().size(), contexte.sousSeuil().size());
        return new AIStockResponse("NOMBRE_PRODUITS", "Catalogue", texte,
                List.of("Categorie", "Produits", "Valeur du stock"), lignes,
                alertesRuptures(), List.of("Produits en rupture", "Résumé du stock", "Valeur du stock"));
    }

    private AIStockResponse ruptures() {
        List<Produit> ruptures = contexte.ruptures();
        if (ruptures.isEmpty()) {
            return new AIStockResponse("RUPTURES", "Aucune rupture",
                    "Aucun produit n'est actuellement a zero en stock. Les " + contexte.nombreProduits()
                            + " produits du catalogue sont disponibles.",
                    List.of(), List.of(), List.of(), List.of("Produits sous le seuil", "Résumé du stock"));
        }
        List<List<String>> lignes = new ArrayList<>();
        List<String> alertes = new ArrayList<>();
        for (Produit p : ruptures) {
            lignes.add(List.of(p.getNom(), p.getCategorie().getNom(),
                    String.valueOf(p.getSeuilAlerte()), montant(p.getPrixUnitaire())));
            alertes.add("Rupture : " + p.getNom() + " (seuil " + p.getSeuilAlerte() + ")");
        }
        String texte = ruptures.size() + " produit(s) sont en rupture de stock. "
                + "Ils ne peuvent plus etre vendus tant qu'aucune entree n'est enregistree.";
        return new AIStockResponse("RUPTURES", ruptures.size() + " produit(s) en rupture", texte,
                List.of("Produit", "Categorie", "Seuil", "Prix unitaire"), lignes, alertes,
                List.of("Produits à réapprovisionner", "Produits bientôt en rupture", "Résumé du stock"));
    }

    private AIStockResponse sousSeuil() {
        List<Produit> faibles = contexte.sousSeuil();
        if (faibles.isEmpty()) {
            return new AIStockResponse("SOUS_SEUIL", "Aucun stock faible",
                    "Aucun produit disponible n'est sous son seuil d'alerte.",
                    List.of(), List.of(), List.of(), List.of("Produits en rupture", "Résumé du stock"));
        }
        List<List<String>> lignes = new ArrayList<>();
        List<String> alertes = new ArrayList<>();
        for (Produit p : faibles) {
            lignes.add(List.of(p.getNom(), p.getCategorie().getNom(),
                    String.valueOf(p.getQuantiteStock()), String.valueOf(p.getSeuilAlerte())));
            alertes.add("Stock faible : " + p.getNom() + " (" + p.getQuantiteStock() + " / seuil " + p.getSeuilAlerte() + ")");
        }
        return new AIStockResponse("SOUS_SEUIL", faibles.size() + " produit(s) sous le seuil",
                "Ces produits sont encore vendables mais leur stock est inferieur ou egal au seuil configure.",
                List.of("Produit", "Categorie", "Stock", "Seuil"), lignes, alertes,
                List.of("Produits en rupture", "Produits à réapprovisionner"));
    }

    private AIStockResponse bientotRupture() {
        List<SuggestionReappro> risques = contexte.suggestions().stream()
                .filter(s -> s.getPriorite().getRang() >= PrioriteReappro.MEDIUM.getRang())
                .filter(s -> s.getQuantiteRecommandee() > 0 || s.getStock() == 0)
                .toList();
        if (risques.isEmpty()) {
            return new AIStockResponse("BIENTOT_RUPTURE", "Pas de rupture imminente",
                    "Aucun produit ne presente de risque de rupture selon la consommation des "
                            + PERIODE_ANALYSE + " derniers jours. Les stocks couvrent la demande estimee.",
                    List.of(), List.of(), List.of(), List.of("Résumé du stock", "Produits à réapprovisionner"));
        }
        List<List<String>> lignes = new ArrayList<>();
        for (SuggestionReappro s : risques) {
            lignes.add(List.of(s.getProduit().getNom(), String.valueOf(s.getStock()),
                    couverture(s), String.valueOf(s.getPointCommande()),
                    String.valueOf(s.getQuantiteRecommandee()), s.getPriorite().getLibelle()));
        }
        String texte = risques.size() + " produit(s) risquent une rupture : leur couverture est inferieure "
                + "au delai de livraison ou a l'horizon souhaite.";
        return new AIStockResponse("BIENTOT_RUPTURE", risques.size() + " risque(s) de rupture", texte,
                List.of("Produit", "Stock", "Couverture", "Point de commande", "A commander", "Priorite"),
                lignes, List.of("Priorite la plus haute : " + risques.get(0).getPriorite().getLibelle()),
                List.of("Produits à réapprovisionner", "Résumé du stock"));
    }

    private AIStockResponse topVendus() {
        List<ProduitVendu> top = contexte.topVendus(TOP);
        if (top.isEmpty()) {
            return new AIStockResponse("TOP_VENDUS", "Aucune vente",
                    "Aucune vente n'est enregistree : impossible de classer les produits.",
                    List.of(), List.of(), List.of(), List.of("Résumé du stock", "Valeur du stock"));
        }
        List<List<String>> lignes = new ArrayList<>();
        int rang = 1;
        for (ProduitVendu p : top) {
            lignes.add(List.of(String.valueOf(rang++), p.nom(), String.valueOf(p.quantite()),
                    montant(p.chiffreAffaires())));
        }
        ProduitVendu premier = top.get(0);
        String texte = "Le produit le plus vendu est « " + premier.nom() + " » avec "
                + premier.quantite() + " unite(s) vendue(s) pour " + montant(premier.chiffreAffaires()) + ".";
        return new AIStockResponse("TOP_VENDUS", "Top " + top.size() + " des produits vendus", texte,
                List.of("Rang", "Produit", "Quantite vendue", "Chiffre d'affaires"), lignes,
                List.of(), List.of("Produits les moins vendus", "Résumé des ventes"));
    }

    private AIStockResponse moinsVendus() {
        Map<Long, Integer> quantites = contexte.quantitesVendues(PERIODE_ANALYSE);
        List<Produit> produits = new ArrayList<>(contexte.produits());
        if (produits.isEmpty()) {
            return new AIStockResponse("MOINS_VENDUS", "Aucun produit",
                    "Le catalogue est vide.", List.of(), List.of(), List.of(), SUGGESTIONS);
        }
        produits.sort(Comparator
                .comparingInt((Produit p) -> quantites.getOrDefault(p.getId(), 0))
                .thenComparing(Produit::getNom));
        List<Produit> derniers = produits.subList(0, Math.min(TOP, produits.size()));
        List<List<String>> lignes = new ArrayList<>();
        for (Produit p : derniers) {
            lignes.add(List.of(p.getNom(), String.valueOf(quantites.getOrDefault(p.getId(), 0)),
                    String.valueOf(p.getQuantiteStock()), montant(p.getValeurStock())));
        }
        String texte = "Classement des produits les moins vendus sur les " + PERIODE_ANALYSE
                + " derniers jours. Les produits a 0 unite n'ont enregistre aucune vente sur la periode.";
        return new AIStockResponse("MOINS_VENDUS", "Produits les moins vendus", texte,
                List.of("Produit", "Vendues (30 j)", "Stock", "Valeur immobilisee"), lignes,
                List.of(), List.of("Produits à faible rotation", "Résumé du stock"));
    }

    private AIStockResponse valeurStock() {
        List<StockContextService.LigneCategorie> categories = contexte.parCategorie();
        List<List<String>> lignes = new ArrayList<>();
        for (StockContextService.LigneCategorie categorie : categories) {
            lignes.add(List.of(categorie.nom(), String.valueOf(categorie.produits()), montant(categorie.valeur())));
        }
        BigDecimal total = contexte.valeurStock();
        String texte = "La valeur totale du stock est de " + montant(total)
                + ", calculee comme la somme de (prix unitaire x quantite disponible) pour chaque produit.";
        return new AIStockResponse("VALEUR_STOCK", "Valeur du stock", texte,
                List.of("Categorie", "Produits", "Valeur"), lignes, alertesRuptures(),
                List.of("Résumé du stock", "Produits à réapprovisionner"));
    }

    private AIStockResponse reapproUrgent() {
        List<SuggestionReappro> urgentes = contexte.suggestions().stream()
                .filter(s -> s.getPriorite() == PrioriteReappro.CRITICAL || s.getPriorite() == PrioriteReappro.HIGH)
                .filter(s -> s.getQuantiteRecommandee() > 0)
                .toList();
        if (urgentes.isEmpty()) {
            List<SuggestionReappro> autres = contexte.suggestions().stream()
                    .filter(SuggestionReappro::isCommandeUtile)
                    .toList();
            if (autres.isEmpty()) {
                return new AIStockResponse("REAPPRO_URGENT", "Aucun reapprovisionnement necessaire",
                        "Aucun produit ne necessite de commande selon le moteur de reapprovisionnement.",
                        List.of(), List.of(), List.of(), List.of("Résumé du stock", "Produits en rupture"));
            }
            urgentes = autres.subList(0, Math.min(TOP, autres.size()));
        }
        int quantite = urgentes.stream().mapToInt(SuggestionReappro::getQuantiteRecommandee).sum();
        BigDecimal valeur = urgentes.stream().map(SuggestionReappro::getValeurEstimee)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<List<String>> lignes = new ArrayList<>();
        for (SuggestionReappro s : urgentes) {
            lignes.add(List.of(s.getProduit().getNom(), String.valueOf(s.getStock()),
                    String.valueOf(s.getPointCommande()), String.valueOf(s.getQuantiteRecommandee()),
                    s.getPriorite().getLibelle(), montant(s.getValeurEstimee())));
        }
        String texte = String.format(Locale.FRENCH,
                "%d produit(s) a commander en priorite, pour un total de %d unite(s) et une valeur estimee de %s.",
                urgentes.size(), quantite, montant(valeur));
        return new AIStockResponse("REAPPRO_URGENT", "Reapprovisionnement prioritaire", texte,
                List.of("Produit", "Stock", "Point de commande", "A commander", "Priorite", "Valeur"), lignes,
                List.of("Le stock ne doit pas etre modifie par l'assistant : utilisez la page Reapprovisionnement."),
                List.of("Produits en rupture", "Résumé du stock", "Top 5 des produits vendus"));
    }

    private AIStockResponse ventesPeriode(long jours, String libelle) {
        LocalDate debut = LocalDate.now().minusDays(Math.max(1, jours) - 1L);
        long nombre = contexte.nombreVentesDepuis(debut);
        long articles = contexte.articlesVendusDepuis(debut);
        BigDecimal ca = contexte.chiffreAffairesDepuis(debut);
        BigDecimal panier = nombre == 0 ? BigDecimal.ZERO
                : ca.divide(BigDecimal.valueOf(nombre), 2, RoundingMode.HALF_UP);

        List<List<String>> lignes = List.of(
                List.of("Ventes", String.valueOf(nombre)),
                List.of("Articles vendus", String.valueOf(articles)),
                List.of("Chiffre d'affaires", montant(ca)),
                List.of("Panier moyen", montant(panier)));
        String texte = nombre == 0
                ? "Aucune vente payee n'est enregistree " + libelle + "."
                : String.format(Locale.FRENCH,
                "%d vente(s) payee(s) %s, soit %d article(s) et %s de chiffre d'affaires "
                        + "(panier moyen %s).", nombre, libelle, articles, montant(ca), montant(panier));
        return new AIStockResponse("VENTES", "Ventes " + libelle, texte,
                List.of("Indicateur", "Valeur"), lignes, List.of(),
                List.of("Top 5 des produits vendus", "Résumé du stock"));
    }

    private AIStockResponse rotationFaible() {
        List<Produit> lents = contexte.rotationFaible(PERIODE_ANALYSE, 1);
        if (lents.isEmpty()) {
            return new AIStockResponse("ROTATION_FAIBLE", "Rotation correcte",
                    "Tous les produits en stock ont enregistre plus d'une vente sur les "
                            + PERIODE_ANALYSE + " derniers jours.",
                    List.of(), List.of(), List.of(), List.of("Produits les moins vendus", "Résumé du stock"));
        }
        Map<Long, Integer> quantites = contexte.quantitesVendues(PERIODE_ANALYSE);
        List<List<String>> lignes = new ArrayList<>();
        BigDecimal immobilise = BigDecimal.ZERO;
        for (Produit p : lents.subList(0, Math.min(TOP, lents.size()))) {
            lignes.add(List.of(p.getNom(), String.valueOf(p.getQuantiteStock()),
                    String.valueOf(quantites.getOrDefault(p.getId(), 0)), montant(p.getValeurStock())));
            immobilise = immobilise.add(p.getValeurStock());
        }
        String texte = lents.size() + " produit(s) en stock se vendent tres peu (<= 1 unite sur "
                + PERIODE_ANALYSE + " jours). Les 5 premiers immobilisent " + montant(immobilise) + ".";
        return new AIStockResponse("ROTATION_FAIBLE", "Produits a faible rotation", texte,
                List.of("Produit", "Stock", "Vendues (30 j)", "Valeur immobilisee"), lignes,
                List.of("Conseil : reduire les prochaines quantites commandees et envisager une promotion."),
                List.of("Produits les moins vendus", "Recommandations"));
    }

    private AIStockResponse resume() {
        List<List<String>> lignes = new ArrayList<>();
        lignes.add(List.of("Produits", String.valueOf(contexte.nombreProduits())));
        lignes.add(List.of("Valeur du stock", montant(contexte.valeurStock())));
        lignes.add(List.of("Ruptures", String.valueOf(contexte.ruptures().size())));
        lignes.add(List.of("Stocks sous le seuil", String.valueOf(contexte.sousSeuil().size())));
        lignes.add(List.of("Ventes (30 j)", String.valueOf(contexte.nombreVentesDepuis(
                LocalDate.now().minusDays(PERIODE_ANALYSE - 1L)))));
        long aCommander = contexte.suggestions().stream().filter(SuggestionReappro::isCommandeUtile).count();
        lignes.add(List.of("Produits a commander", String.valueOf(aCommander)));

        String texte = "Etat general : " + contexte.nombreProduits() + " produit(s), "
                + contexte.ruptures().size() + " rupture(s) et " + contexte.sousSeuil().size()
                + " stock(s) faible(s). " + aCommander
                + " produit(s) ont une quantite de reapprovisionnement recommandee.";
        return new AIStockResponse("RESUME", "Resume de l'etat du stock", texte,
                List.of("Indicateur", "Valeur"), lignes, alertesRuptures(),
                List.of("Recommandations", "Produits à réapprovisionner", "Top 5 des produits vendus"));
    }

    private AIStockResponse recommandations() {
        List<Produit> ruptures = contexte.ruptures();
        List<Produit> faibles = contexte.sousSeuil();
        List<Produit> lents = contexte.rotationFaible(PERIODE_ANALYSE, 1);
        long commandes = contexte.suggestions().stream().filter(SuggestionReappro::isCommandeUtile).count();

        List<List<String>> lignes = new ArrayList<>();
        if (!ruptures.isEmpty()) {
            lignes.add(List.of("Critique", "Reapprovisionner immediatement", noms(ruptures)));
        }
        if (!faibles.isEmpty()) {
            lignes.add(List.of("Eleve", "Passer commande avant la prochaine vente",
                    noms(faibles)));
        }
        if (commandes > 0) {
            lignes.add(List.of("Moyen", "Utiliser les quantites recommandees par Smart Replenishment",
                    commandes + " produit(s) concernes"));
        }
        if (!lents.isEmpty()) {
            lignes.add(List.of("Faible", "Reduire les commandes et promouvoir les stocks dormants",
                    noms(lents)));
        }
        if (lignes.isEmpty()) {
            return new AIStockResponse("RECOMMANDATIONS", "Stock sain",
                    "Aucune action urgente : pas de rupture, pas de stock sous le seuil et une rotation correcte. "
                            + "Continuez a suivre les mouvements de stock.",
                    List.of(), List.of(), List.of(), List.of("Résumé du stock", "Valeur du stock"));
        }
        String texte = "Recommandations basees sur l'etat reel du stock, les ventes des "
                + PERIODE_ANALYSE + " derniers jours et le moteur de reapprovisionnement. "
                + "L'assistant propose, l'administrateur decide.";
        return new AIStockResponse("RECOMMANDATIONS", "Recommandations de gestion", texte,
                List.of("Priorite", "Action", "Produits"), lignes, List.of(),
                List.of("Résumé du stock", "Produits à réapprovisionner"));
    }

    private AIStockResponse inconnu() {
        String texte = """
                Je n'ai pas reconnu cette question. Je peux analyser le catalogue, les ruptures,
                les stocks faibles, les risques de rupture, les ventes, la valeur du stock, la rotation
                et le reapprovisionnement. Posez par exemple : « Quels produits sont en rupture ? »,
                « Combien de produits avons-nous ? » ou, en anglais, « What is the stock value? ».
                """.replaceAll("\\s+", " ").trim();
        return new AIStockResponse("INCONNU", "Question non reconnue", texte,
                List.of(), List.of(), List.of(), SUGGESTIONS);
    }

    // ------------------------------------------------------------------
    // Synthese externe facultative
    // ------------------------------------------------------------------

    private AIStockResponse avecNarration(String question, AIStockResponse reponse) {
        if (!narrateur.estConfigure()) {
            return reponse;
        }
        Optional<String> synthese = narrateur.completer(question, faits(reponse));
        if (synthese.isEmpty()) {
            return reponse;
        }
        String texte = reponse.texte() + "\n\nSynthese " + narrateur.nomModele() + " : " + synthese.get();
        return new AIStockResponse(reponse.intention(), reponse.titre(), texte,
                reponse.colonnes(), reponse.lignes(), reponse.alertes(), reponse.suggestions(), "LOCAL+IA");
    }

    /** Faits envoyes au modele : texte court, sans donnee personnelle. */
    private String faits(AIStockResponse reponse) {
        StringBuilder faits = new StringBuilder();
        faits.append(reponse.titre()).append(". ").append(reponse.texte()).append('\n');
        if (reponse.hasTable()) {
            faits.append(String.join(" | ", reponse.colonnes())).append('\n');
            reponse.lignes().stream().limit(10)
                    .forEach(ligne -> faits.append(String.join(" | ", ligne)).append('\n'));
        }
        return faits.toString();
    }

    // ------------------------------------------------------------------
    // Utilitaires
    // ------------------------------------------------------------------

    private String couverture(SuggestionReappro s) {
        return s.getCouvertureJours() == null ? "—" : decimal(s.getCouvertureJours()) + " j";
    }

    private String noms(List<Produit> produits) {
        return produits.stream().limit(4).map(Produit::getNom)
                .reduce((a, b) -> a + ", " + b).orElse("—");
    }

    private List<String> alertesRuptures() {
        return contexte.ruptures().stream().limit(5)
                .map(p -> "Rupture : " + p.getNom()).toList();
    }

    private String montant(BigDecimal valeur) {
        DecimalFormat format = new DecimalFormat("#,##0.00",
                DecimalFormatSymbols.getInstance(Locale.FRENCH));
        return format.format(valeur == null ? BigDecimal.ZERO : valeur) + " DT";
    }

    private String decimal(double valeur) {
        return new DecimalFormat("0.0", DecimalFormatSymbols.getInstance(Locale.FRENCH)).format(valeur);
    }
}
