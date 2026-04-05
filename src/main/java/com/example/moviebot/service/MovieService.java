package com.example.moviebot.service;

import com.example.moviebot.dto.MovieDto;
import com.example.moviebot.entity.Movie;
import com.example.moviebot.integration.OllamaClient;
import com.example.moviebot.integration.TmdbClient;
import com.example.moviebot.parser.ArticleParser;
import com.example.moviebot.repository.MovieRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
public class MovieService {

    private final MovieRepository movieRepository;
    private final TmdbClient tmdbClient;
    private final OllamaClient ollamaClient;
    private final ArticleParser articleParser;

    public MovieService(MovieRepository movieRepository,
                        TmdbClient tmdbClient,
                        OllamaClient ollamaClient,
                        ArticleParser articleParser) {
        this.movieRepository = movieRepository;
        this.tmdbClient = tmdbClient;
        this.ollamaClient = ollamaClient;
        this.articleParser = articleParser;
    }

    @Transactional
    public List<Movie> addMoviesFromUrl(String url) {
        String articleText = articleParser.extractText(url);
        log.info("Article text before sending to Ollama:\n{}", articleText);

        List<String> titles = ollamaClient.extractMovieTitles(articleText);
        log.info("Ollama found {} titles from URL: {}", titles.size(), url);

        List<Movie> saved = new ArrayList<>();

        for (String title : titles) {
            Optional<MovieDto> dtoOpt = tmdbClient.findMovieByTitle(title);
            if (dtoOpt.isEmpty()) {
                log.debug("TMDB found nothing for title: {}", title);
                continue;
            }

            MovieDto dto = dtoOpt.get();
            Integer releaseYear = parseYear(dto.getYear());

            if (movieRepository.existsByTitleAndReleaseYear(dto.getTitle(), releaseYear)) {
                log.debug("Movie already exists, skipping: {} ({})", dto.getTitle(), releaseYear);
                continue;
            }

            Movie movie = Movie.builder()
                    .title(dto.getTitle())
                    .type(dto.getType())
                    .genre(dto.getGenre())
                    .actors(dto.getActors())
                    .releaseYear(releaseYear)
                    .description(dto.getPlot())
                    .sourceUrl(url)
                    .createdAt(LocalDateTime.now())
                    .build();

            saved.add(movieRepository.save(movie));
            log.info("Movie saved: {} ({})", movie.getTitle(), movie.getReleaseYear());
        }

        log.info("Total saved: {} movie(s) from URL: {}", saved.size(), url);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Movie> getLastMovies() {
        return movieRepository.findTop10ByOrderByCreatedAtDesc();
    }

    private Integer parseYear(String year) {
        if (year == null || year.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(year.strip().substring(0, 4));
        } catch (NumberFormatException ex) {
            log.warn("Cannot parse year: {}", year);
            return null;
        }
    }
}
