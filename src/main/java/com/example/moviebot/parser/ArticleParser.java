package com.example.moviebot.parser;

import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Slf4j
@Component
public class ArticleParser {

    private static final int JSOUP_TIMEOUT_MS = 15_000;

    public String extractText(String url) {
        log.info("Downloading article from URL: {}", url);
        try {
            Document document = Jsoup.connect(url)
                    .timeout(JSOUP_TIMEOUT_MS)
                    .userAgent("Mozilla/5.0 (compatible; MovieBot/1.0)")
                    .get();
            String text = document.text();
            log.info("Downloaded {} chars from {}", text.length(), url);
            return text;
        } catch (IOException ex) {
            log.error("Failed to download article from {}: {}", url, ex.getMessage());
            throw new ArticleParseException("Cannot download article: " + ex.getMessage(), ex);
        }
    }

    public static class ArticleParseException extends RuntimeException {
        public ArticleParseException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
