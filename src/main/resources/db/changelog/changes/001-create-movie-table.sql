--liquibase formatted sql

--changeset initial:001
CREATE TABLE movie (
    id           UUID      PRIMARY KEY,
    title        TEXT      NOT NULL,
    type         TEXT,
    genre        TEXT,
    actors       TEXT,
    release_year INT,
    description  TEXT,
    source_url   TEXT,
    created_at   TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_movie_title      ON movie (title);
CREATE INDEX idx_movie_created_at ON movie (created_at);
