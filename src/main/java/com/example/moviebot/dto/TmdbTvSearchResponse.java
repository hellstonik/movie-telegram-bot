package com.example.moviebot.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

@Data
public class TmdbTvSearchResponse {

    @JsonProperty("results")
    private List<TmdbTvResult> results;
}
