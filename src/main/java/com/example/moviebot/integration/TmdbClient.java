package com.example.moviebot.integration;

import com.example.moviebot.dto.MovieDto;
import com.example.moviebot.dto.TmdbMovieResult;
import com.example.moviebot.dto.TmdbSearchResponse;
import com.example.moviebot.dto.TmdbTvResult;
import com.example.moviebot.dto.TmdbTvSearchResponse;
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
            Map.entry(37,    "Western"),
            Map.entry(10759, "Action & Adventure"),
            Map.entry(10762, "Kids"),
            Map.entry(10763, "News"),
            Map.entry(10764, "Reality"),
            Map.entry(10765, "Sci-Fi & Fantasy"),
            Map.entry(10766, "Soap"),
            Map.entry(10767, "Talk"),
            Map.entry(10768, "War & Politics")
    );

    private final WebClient webClient;
    private final String apiKey;

    public TmdbClient(WebClient.Builder webClientBuilder,
                      @Value("${tmdb.base-url}") String baseUrl,
                      @Value("${tmdb.api-key}") String apiKey) {
        this.webClient = webClientBuilder.baseUrl(baseUrl).build();
        this.apiKey = apiKey;
    }

    public Optional<MovieDto> findByTitle(String title) {
        Optional<MovieDto> movie = searchMovie(title);
        if (movie.isPresent()) {
            return movie;
        }
        log.debug("No movie found for '{}', trying TV search", title);
        return searchTv(title);
    }

    private Optional<MovieDto> searchMovie(String title) {
        log.debug("Searching TMDB movies for: {}", title);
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
                                log.warn("TMDB movie search error for '{}': {}", title, resp.statusCode());
                                return Mono.empty();
                            })
                    .bodyToMono(TmdbSearchResponse.class)
                    .timeout(TIMEOUT)
                    .onErrorResume(ex -> {
                        log.error("Error searching movie '{}': {}", title, ex.getMessage());
                        return Mono.empty();
                    })
                    .block();

            if (response == null || response.getResults() == null || response.getResults().isEmpty()) {
                return Optional.empty();
            }

            TmdbMovieResult result = response.getResults().get(0);
            log.debug("Movie found: '{}' for query '{}'", result.getTitle(), title);

            MovieDto dto = new MovieDto();
            dto.setTitle(result.getTitle());
            dto.setYear(extractYear(result.getReleaseDate()));
            dto.setPlot(result.getOverview());
            dto.setType("movie");
            dto.setGenre(resolveGenres(result.getGenreIds()));

            return Optional.of(dto);
        } catch (Exception ex) {
            log.error("Unexpected error searching movie '{}': {}", title, ex.getMessage());
            return Optional.empty();
        }
    }

    private Optional<MovieDto> searchTv(String title) {
        log.debug("Searching TMDB TV shows for: {}", title);
        try {
            TmdbTvSearchResponse response = webClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/3/search/tv")
                            .queryParam("query", title)
                            .queryParam("api_key", apiKey)
                            .queryParam("language", "en-US")
                            .build())
                    .retrieve()
                    .onStatus(
                            status -> status.is4xxClientError() || status.is5xxServerError(),
                            resp -> {
                                log.warn("TMDB TV search error for '{}': {}", title, resp.statusCode());
                                return Mono.empty();
                            })
                    .bodyToMono(TmdbTvSearchResponse.class)
                    .timeout(TIMEOUT)
                    .onErrorResume(ex -> {
                        log.error("Error searching TV '{}': {}", title, ex.getMessage());
                        return Mono.empty();
                    })
                    .block();

            if (response == null || response.getResults() == null || response.getResults().isEmpty()) {
                return Optional.empty();
            }

            TmdbTvResult result = response.getResults().get(0);
            log.debug("TV show found: '{}' for query '{}'", result.getName(), title);

            MovieDto dto = new MovieDto();
            dto.setTitle(result.getName());
            dto.setYear(extractYear(result.getFirstAirDate()));
            dto.setPlot(result.getOverview());
            dto.setType("tv");
            dto.setGenre(resolveGenres(result.getGenreIds()));

            return Optional.of(dto);
        } catch (Exception ex) {
            log.error("Unexpected error searching TV '{}': {}", title, ex.getMessage());
            return Optional.empty();
        }
    }

    private String extractYear(String date) {
        if (date != null && date.length() >= 4) {
            return date.substring(0, 4);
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
