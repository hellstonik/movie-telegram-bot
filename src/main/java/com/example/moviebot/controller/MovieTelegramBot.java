package com.example.moviebot.controller;

import com.example.moviebot.config.TelegramBotProperties;
import com.example.moviebot.entity.Movie;
import com.example.moviebot.parser.ArticleParser;
import com.example.moviebot.service.MovieService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.net.MalformedURLException;
import java.net.URL;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Component
public class MovieTelegramBot extends TelegramLongPollingBot {

    public static void main(String[] args) {
        System.out.println(UUID.randomUUID());
        System.out.println(UUID.randomUUID());
        System.out.println(UUID.randomUUID());
    }

    private static final String CMD_START = "/start";
    private static final String CMD_HELP  = "/help";
    private static final String CMD_ADD   = "/add";
    private static final String CMD_LIST  = "/list";

    private final MovieService movieService;
    private final String botUsername;

    public MovieTelegramBot(TelegramBotProperties properties, MovieService movieService) {
        super(properties.token());
        this.botUsername = properties.username();
        this.movieService = movieService;
    }

    @Override
    public String getBotUsername() {
        return botUsername;
    }

    @Override
    public void onUpdateReceived(Update update) {
        if (!update.hasMessage() || !update.getMessage().hasText()) {
            return;
        }

        long chatId = update.getMessage().getChatId();
        String text  = update.getMessage().getText().strip();

        String reply = handleCommand(chatId, text);
        sendReply(chatId, reply);
    }

    private String handleCommand(long chatId, String text) {
        if (text.equals(CMD_START)) {
            return """
                    Welcome to Movie Bot!
                    Send /add <url> to parse movies.""";
        }

        if (text.equals(CMD_HELP)) {
            return """
                    Available commands:
                    /start — welcome message
                    /help  — list of commands
                    /add <url> — parse and save movies from article
                    /list  — show last 10 added movies""";
        }

        if (text.startsWith(CMD_ADD)) {
            return handleAdd(text);
        }

        if (text.equals(CMD_LIST)) {
            return handleList();
        }

        return "Unknown command. Use /help to see available commands.";
    }

    private String handleAdd(String text) {
        String[] parts = text.split("\\s+", 2);
        if (parts.length < 2 || parts[1].isBlank()) {
            return "Please provide a URL. Usage: /add <url>";
        }

        String url = parts[1].strip();
        if (!isValidUrl(url)) {
            return "Invalid URL: " + url;
        }

        try {
            List<Movie> movies = movieService.addMoviesFromUrl(url);
            return "Added " + movies.size() + " movie(s).";
        } catch (ArticleParser.ArticleParseException ex) {
            log.error("Parse error for URL {}: {}", url, ex.getMessage());
            return "Failed to parse article: " + ex.getMessage();
        } catch (Exception ex) {
            log.error("Unexpected error processing URL {}: {}", url, ex.getMessage());
            return "An unexpected error occurred. Please try again later.";
        }
    }

    private String handleList() {
        List<Movie> movies = movieService.getLastMovies();
        if (movies.isEmpty()) {
            return "No movies added yet. Use /add <url> to add movies.";
        }

        StringBuilder sb = new StringBuilder();
        AtomicInteger index = new AtomicInteger(1);
        movies.forEach(movie -> {
            sb.append(index.getAndIncrement())
              .append(". ")
              .append(movie.getTitle());
            if (movie.getReleaseYear() != null) {
                sb.append(" (").append(movie.getReleaseYear()).append(")");
            }
            sb.append("\n");
        });

        return sb.toString().strip();
    }

    private void sendReply(long chatId, String text) {
        SendMessage message = SendMessage.builder()
                .chatId(chatId)
                .text(text)
                .build();
        try {
            execute(message);
        } catch (TelegramApiException ex) {
            log.error("Failed to send message to chat {}: {}", chatId, ex.getMessage());
        }
    }

    private boolean isValidUrl(String url) {
        try {
            new URL(url).toURI();
            return url.startsWith("http://") || url.startsWith("https://");
        } catch (Exception ex) {
            return false;
        }
    }
}
