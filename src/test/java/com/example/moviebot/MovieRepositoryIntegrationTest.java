package com.example.moviebot;

import com.example.moviebot.entity.Movie;
import com.example.moviebot.repository.MovieRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class MovieRepositoryIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16")
            .withDatabaseName("movies_test")
            .withUsername("user")
            .withPassword("password");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private MovieRepository movieRepository;

    @Test
    void shouldPersistMovie() {
        Movie movie = Movie.builder()
                .title("Inception")
                .releaseYear(2010)
                .genre("Action, Adventure, Sci-Fi")
                .actors("Leonardo DiCaprio")
                .description("A thief who steals corporate secrets.")
                .sourceUrl("https://example.com/article")
                .createdAt(LocalDateTime.now())
                .build();

        Movie saved = movieRepository.save(movie);

        assertThat(saved.getId()).isNotNull();
        assertThat(movieRepository.findById(saved.getId())).isPresent();
    }

    @Test
    void shouldFindTop10ByCreatedAtDesc() {
        for (int i = 1; i <= 12; i++) {
            movieRepository.save(Movie.builder()
                    .title("Movie " + i)
                    .releaseYear(2000 + i)
                    .createdAt(LocalDateTime.now().plusSeconds(i))
                    .build());
        }

        List<Movie> top10 = movieRepository.findTop10ByOrderByCreatedAtDesc();

        assertThat(top10).hasSize(10);
        assertThat(top10.get(0).getTitle()).isEqualTo("Movie 12");
    }

    @Test
    void shouldDetectDuplicateByTitleAndYear() {
        movieRepository.save(Movie.builder()
                .title("Interstellar")
                .releaseYear(2014)
                .createdAt(LocalDateTime.now())
                .build());

        assertThat(movieRepository.existsByTitleAndReleaseYear("Interstellar", 2014)).isTrue();
        assertThat(movieRepository.existsByTitleAndReleaseYear("Interstellar", 2015)).isFalse();
    }
}
