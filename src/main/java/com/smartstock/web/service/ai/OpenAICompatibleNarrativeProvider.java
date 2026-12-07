package com.smartstock.web.service.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Appel optionnel a une API compatible OpenAI (OpenAI, Azure OpenAI, Ollama,
 * LM Studio...). L'URL, le modele et la cle sont configurables.
 *
 * <p>Securite : la cle n'est lue que depuis une variable d'environnement
 * (`SMARTSTOCK_AI_API_KEY`), n'est jamais journalisee ni renvoyee au navigateur.
 * En cas d'erreur reseau, de quota ou de reponse invalide, la methode renvoie
 * {@link Optional#empty()} : l'assistant bascule alors sur le moteur local.</p>
 *
 * <p>Le texte envoye ne contient que des agregats de stock et de ventes,
 * jamais d'identifiants, de mots de passe ou de donnees personnelles.</p>
 */
@Component
public class OpenAICompatibleNarrativeProvider implements AIStockNarrativeProvider {

    private static final Logger log = LoggerFactory.getLogger(OpenAICompatibleNarrativeProvider.class);

    private static final String CONSIGNE = """
            Tu es un assistant de gestion de stock. On te fournit une question et des faits
            deja calcules a partir de la base. Redige en francais 2 a 4 phrases maximum,
            uniquement avec ces faits. N'invente aucun chiffre, aucun produit, aucune vente.
            Si un fait manque, dis-le. Ne donne aucun conseil financier risque.
            """;

    private final boolean actif;
    private final String cleApi;
    private final String modele;
    private final RestClient client;

    public OpenAICompatibleNarrativeProvider(
            @Value("${smartstock.ai.enabled:false}") boolean actif,
            @Value("${smartstock.ai.api-key:}") String cleApi,
            @Value("${smartstock.ai.base-url:https://api.openai.com/v1}") String baseUrl,
            @Value("${smartstock.ai.model:gpt-4o-mini}") String modele,
            @Value("${smartstock.ai.timeout-seconds:8}") int timeoutSecondes) {
        this.actif = actif;
        this.cleApi = cleApi == null ? "" : cleApi.trim();
        this.modele = modele;

        var fabrique = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        Duration delai = Duration.ofSeconds(Math.max(2, timeoutSecondes));
        fabrique.setConnectTimeout(delai);
        fabrique.setReadTimeout(delai);
        this.client = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(fabrique)
                .build();
    }

    @Override
    public boolean estConfigure() {
        return actif && !cleApi.isBlank();
    }

    @Override
    public String nomModele() {
        return modele;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Optional<String> completer(String question, String faits) {
        if (!estConfigure()) {
            return Optional.empty();
        }
        try {
            Map<String, Object> corps = Map.of(
                    "model", modele,
                    "temperature", 0.2,
                    "max_tokens", 300,
                    "messages", List.of(
                            Map.of("role", "system", "content", CONSIGNE),
                            Map.of("role", "user", "content",
                                    "Question : " + question + "\nFaits :\n" + faits)));

            Map<String, Object> reponse = client.post()
                    .uri("/chat/completions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + cleApi)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(corps)
                    .retrieve()
                    .body(Map.class);

            if (reponse == null) {
                return Optional.empty();
            }
            List<Map<String, Object>> choix = (List<Map<String, Object>>) reponse.get("choices");
            if (choix == null || choix.isEmpty()) {
                return Optional.empty();
            }
            Map<String, Object> message = (Map<String, Object>) choix.get(0).get("message");
            if (message == null || message.get("content") == null) {
                return Optional.empty();
            }
            String texte = String.valueOf(message.get("content")).trim();
            return texte.isEmpty() ? Optional.empty() : Optional.of(texte);
        } catch (RuntimeException e) {
            // Aucun secret dans le log : uniquement le type d'erreur.
            log.warn("Assistant IA : synthese externe ignoree ({})", e.getClass().getSimpleName());
            return Optional.empty();
        }
    }
}
