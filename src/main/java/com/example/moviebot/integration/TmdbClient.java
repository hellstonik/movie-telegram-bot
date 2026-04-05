package com.example.moviebot.integration;

import com.example.moviebot.dto.MovieDto;
import com.example.moviebot.dto.TmdbMovieResult;
import com.example.moviebot.dto.TmdbSearchResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Component
public class TmdbClient {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private static final Map<Integer, String> GENRE_MAP = Map.ofEntries(
            Map.entry(28,    "Action"),
            Map.entry(12,    "Adventure"),
            Map.entry(16,    "Animation"),
            Map.entry(35,    "Comedy"),
            Map.entry(80,    "Crime"),
            Map.entry(99,    "Documentary"),
            Map.entry(18,    "Drama"),
            Map.entry(10751, "Family"),
            Map.entry(14,    "Fantasy"),
            Map.entry(36,    "History"),
            Map.entry(27,    "Horror"),
            Map.entry(10402, "Music"),
            Map.entry(9648,  "Mystery"),
            Map.entry(10749, "Romance"),
            Map.entry(878,   "Science Fiction"),
            Map.entry(10770, "TV Movie"),
            Map.entry(53,    "Thriller"),
            Map.entry(10752, "War"),
            Map.entry(37,    "Western")
    );

    private final WebClient webClient;
    private final String apiKey;

    public TmdbClient(WebClient.Builder webClientBuilder,
                      @Value("${tmdb.base-url}") String baseUrl,
                      @Value("${tmdb.api-key}") String apiKey) {
        this.webClient = webClientBuilder.baseUrl(baseUrl).build();
        this.apiKey = apiKey;
    }

    public Optional<MovieDto> findMovieByTitle(String title) {
        log.debug("Fetching movie from TMDB: {}", title);
        try {
            TmdbSearchResponse response = webClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/3/search/movie")
                            .queryParam("query", title)
                            .queryParam("api_key", apiKey)
                            .queryParam("language", "en-US")
                            .build())
                    .retrieve()
                    .onStatus(
                            status -> status.is4xxClientError() || status.is5xxServerError(),
                            resp -> {
                                log.warn("TMDB API error for title '{}': {}", title, resp.statusCode());
                                return Mono.empty();
                            })
                    .bodyToMono(TmdbSearchResponse.class)
                    .timeout(TIMEOUT)
                    .onErrorResume(ex -> {
                        log.error("Error fetching movie '{}' from TMDB: {}", title, ex.getMessage());
                        return Mono.empty();
                    })
                    .block();

            if (response == null || response.getResults() == null || response.getResults().isEmpty()) {
                log.debug("No TMDB result for title: {}", title);
                return Optional.empty();
            }

            TmdbMovieResult result = response.getResults().get(0);
            log.debug("Found result for title: {}, result {}", title, result.getTitle());

            MovieDto dto = new MovieDto();
            dto.setTitle(result.getTitle());
            dto.setYear(extractYear(result.getReleaseDate()));
            dto.setPlot(result.getOverview());
            dto.setType("movie");
            dto.setGenre(resolveGenres(result.getGenreIds()));

            return Optional.of(dto);
        } catch (Exception ex) {
            log.error("Unexpected error fetching movie '{}': {}", title, ex.getMessage());
            return Optional.empty();
        }
    }

    private String extractYear(String releaseDate) {
        if (releaseDate != null && releaseDate.length() >= 4) {
            return releaseDate.substring(0, 4);
        }
        return null;
    }

    private String resolveGenres(List<Integer> genreIds) {
        if (genreIds == null || genreIds.isEmpty()) {
            return null;
        }
        return genreIds.stream()
                .map(id -> GENRE_MAP.getOrDefault(id, String.valueOf(id)))
                .collect(Collectors.joining(", "));
    }
}
