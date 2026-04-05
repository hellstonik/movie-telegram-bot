package com.example.moviebot.integration;

import com.example.moviebot.dto.MovieDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Optional;

@Slf4j
@Component
public class OmdbClient {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final WebClient webClient;
    private final String apiKey;

    public OmdbClient(WebClient.Builder webClientBuilder,
                      @Value("${omdb.base-url}") String baseUrl,
                      @Value("${omdb.api-key}") String apiKey) {
        this.webClient = webClientBuilder.baseUrl(baseUrl).build();
        this.apiKey = apiKey;
    }

    public Optional<MovieDto> findMovieByTitle(String title) {
        log.debug("Fetching movie from OMDb: {}", title);
        try {
            MovieDto dto = webClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .queryParam("t", title)
                            .queryParam("apikey", apiKey)
                            .build()
                    )
                    .retrieve()
                    .onStatus(
                            status -> status.is4xxClientError() || status.is5xxServerError(),
                            response -> {
                                log.warn("OMDb API error for title '{}': {}", title, response.statusCode());
                                return Mono.empty();
                            })
                    .bodyToMono(MovieDto.class)
                    .timeout(TIMEOUT)
                    .onErrorResume(ex -> {
                        log.error("Error fetching movie '{}' from OMDb: {}", title, ex.getMessage());
                        return Mono.empty();
                    })
                    .block();

            if (dto == null || !"True".equalsIgnoreCase(dto.getResponse())) {
                log.debug("No OMDb result for title: {}", title);
                return Optional.empty();
            } else {
                log.debug("Found result for title: {}, result {}", title, dto.getTitle());
            }

            return Optional.of(dto);
        } catch (Exception ex) {
            log.error("Unexpected error fetching movie '{}': {}", title, ex.getMessage());
            return Optional.empty();
        }
    }
}
