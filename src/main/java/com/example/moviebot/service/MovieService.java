package com.example.moviebot.service;

import com.example.moviebot.dto.MovieDto;
import com.example.moviebot.entity.Movie;
import com.example.moviebot.integration.OmdbClient;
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
    private final OmdbClient omdbClient;
    private final ArticleParser articleParser;

    public MovieService(MovieRepository movieRepository,
                        OmdbClient omdbClient,
                        ArticleParser articleParser) {
        this.movieRepository = movieRepository;
        this.omdbClient = omdbClient;
        this.articleParser = articleParser;
    }

    @Transactional
    public List<Movie> addMoviesFromUrl(String url) {
        List<String> titles = articleParser.extractMovieTitles(url);
        List<Movie> saved = new ArrayList<>();

        for (String title : titles) {
            Optional<MovieDto> dtoOpt = omdbClient.findMovieByTitle(title);
            if (dtoOpt.isEmpty()) {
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

        log.info("Movies saved: {} from URL {}", saved.size(), url);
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
            // OMDb sometimes returns ranges like "2010-2015"
            return Integer.parseInt(year.strip().substring(0, 4));
        } catch (NumberFormatException ex) {
            log.warn("Cannot parse year: {}", year);
            return null;
        }
    }
}
