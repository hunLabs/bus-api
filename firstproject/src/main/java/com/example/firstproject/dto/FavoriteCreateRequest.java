package com.example.firstproject.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FavoriteCreateRequest(
        @NotBlank String depPlace,
        @NotBlank String arrPlace,
        @Size(max = 30) String label
) {}
