package com.example.moviebot.parser;

import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Component
public class ArticleParser {

    public static void main(String[] args) {
        System.out.println("DOCKER_HOST: " + System.getenv("DOCKER_HOST"));
        System.out.println("TEMP: " + System.getenv("TEMP"));
    }

    private static final int MAX_TITLES = 50;
    private static final int MIN_TITLE_LENGTH = 2;
    private static final int JSOUP_TIMEOUT_MS = 15_000;

    public List<String> extractMovieTitles(String url) {
        log.info("Parsing started for URL: {}", url);

        Document document;
        try {
            document = Jsoup.connect(url)
                    .timeout(JSOUP_TIMEOUT_MS)
                    .userAgent("Mozilla/5.0 (compatible; MovieBot/1.0)")
                    .get();
        } catch (IOException ex) {
            log.error("Failed to download article from {}: {}", url, ex.getMessage());
            throw new ArticleParseException("Cannot download article: " + ex.getMessage(), ex);
        }

        Elements elements = document.select("h1, h2, h3, li");
        Set<String> titles = new LinkedHashSet<>();

        for (var element : elements) {
            String text = element.text().strip();
            if (text.length() >= MIN_TITLE_LENGTH && titles.size() < MAX_TITLES) {
                titles.add(text);
            }
        }

        log.info("Movies found: {} titles extracted from {}", titles.size(), url);
        return List.copyOf(titles);
    }

    public static class ArticleParseException extends RuntimeException {
        public ArticleParseException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
