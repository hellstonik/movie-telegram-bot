package com.example.moviebot.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class OllamaResponse {

    @JsonProperty("response")
    private String response;

    @JsonProperty("done")
    private boolean done;
}
