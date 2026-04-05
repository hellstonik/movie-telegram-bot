package com.example.moviebot.integration;

import com.example.moviebot.dto.OllamaRequest;
import com.example.moviebot.dto.OllamaResponse;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;

@Slf4j
@Component
public class OllamaClient {

    private static final Duration TIMEOUT = Duration.ofSeconds(180);
    private static final int MAX_TEXT_LENGTH = 500;

  /*  private static final String PROMPT_TEMPLATE = """
            You are a movie title extractor. Given text from an article, extract all movie and TV show titles mentioned.
            Return ONLY a valid JSON array of title strings, no other text.
            If no titles found, return [].

            Example output: ["The Matrix", "Inception", "The Dark Knight"]

            Article text:
            %s
            """;
*/

    private static final String PROMPT_TEMPLATE = """
        Your task: read the article text below and output a JSON array of movie and TV show titles found in it.
        
        CRITICAL RULES:
        1. Output ONLY the JSON array. No explanations, no code fences, no markdown, no extra text.
        2. ALL titles MUST be in Latin characters (English alphabet) ONLY. NO Cyrillic letters allowed.
        3. Convert any Cyrillic titles to Latin as follows:
           - If the movie/TV show has an official English title, use that
           - Otherwise, use transliteration (phonetic conversion to Latin letters)
        4. Keep year information and words like "TV series", "film", "сериал", "фильм" - but convert them to English
        5. For year ranges, use a simple hyphen (not en-dash): "2005-2013" instead of "2005–2013"
        6. Return valid JSON syntax with double quotes
        
        CONVERSION EXAMPLES:
        - "Бригада (2002)" -> "Brigada (2002)"
        - "Офис (сериал 2005–2013)" -> "The Office (TV series 2005-2013)"
        - "Друзья (1994–2004)" -> "Friends (1994-2004)"
        - "Ирония судьбы (1975)" -> "The Irony of Fate (1975)"
        - "Слово пацана (2023)" -> "Slovo Patsana (2023)" or official title if exists
        
        TRANSLITERATION RULES for common Cyrillic:
        А->A, Б->B, В->V, Г->G, Д->D, Е->E, Ё->E, Ж->Zh, З->Z, И->I, Й->Y,
        К->K, Л->L, М->M, Н->N, О->O, П->P, Р->R, С->S, Т->T, У->U, Ф->F,
        Х->Kh, Ц->Ts, Ч->Ch, Ш->Sh, Щ->Shch, Ъ->'', Ы->Y, Ь->'', Э->E, Ю->Yu, Я->Ya
        
        If nothing found, output: []
        
        Article text:
        ###
        %s
        ###
        
        Output (JSON array with Latin characters only):
        """;

    private final WebClient webClient;
    private final String model;
    private final ObjectMapper objectMapper;

    public OllamaClient(WebClient.Builder webClientBuilder,
                        @Value("${ollama.base-url}") String baseUrl,
                        @Value("${ollama.model}") String model,
                        ObjectMapper objectMapper) {
        this.webClient = webClientBuilder.baseUrl(baseUrl).build();
        this.model = model;
        this.objectMapper = objectMapper;
    }

    public List<String> extractMovieTitles(String text) {
        String truncated = text.length() > MAX_TEXT_LENGTH
                ? text.substring(0, MAX_TEXT_LENGTH)
                : text;

        String prompt = PROMPT_TEMPLATE.formatted(truncated);
        OllamaRequest request = new OllamaRequest(model, prompt, false);

        log.debug("Sending text to Ollama (model={}, chars={})", model, truncated.length());

        OllamaResponse response = webClient.post()
                .uri("/api/generate")
                .bodyValue(request)
                .retrieve()
                .onStatus(
                        status -> status.is4xxClientError() || status.is5xxServerError(),
                        resp -> {
                            log.warn("Ollama API error: {}", resp.statusCode());
                            return Mono.empty();
                        })
                .bodyToMono(OllamaResponse.class)
                .timeout(TIMEOUT)
                .onErrorResume(ex -> {
                    log.error("Error calling Ollama: {}", ex.getMessage());
                    return Mono.empty();
                })
                .block();

        if (response == null || response.getResponse() == null) {
            log.warn("Empty response from Ollama");
            return List.of();
        }

        log.info("Ollama response: {}", response.getResponse());
        List<String> titles = parseJsonArray(response.getResponse());
        log.info("Ollama extracted {} movie titles", titles.size());
        return titles;
    }

    private List<String> parseJsonArray(String text) {
        int start = text.indexOf('[');
        int end = text.lastIndexOf(']');

        if (start == -1 || end == -1 || start > end) {
            log.warn("No JSON array found in Ollama response: {}", text);
            return List.of();
        }

        String json = text.substring(start, end + 1);
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception ex) {
            log.error("Failed to parse Ollama JSON array: {}", json);
            return List.of();
        }
    }
}
