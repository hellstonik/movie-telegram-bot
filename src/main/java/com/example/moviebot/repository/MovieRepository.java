package com.example.moviebot.repository;

import com.example.moviebot.entity.Movie;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface MovieRepository extends JpaRepository<Movie, UUID> {

    List<Movie> findTop10ByOrderByCreatedAtDesc();

    boolean existsByTitleAndReleaseYear(String title, Integer releaseYear);
}
