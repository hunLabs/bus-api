package com.example.firstproject.dto;

import java.util.List;

public record FavoriteBatchExistsRequest(
        List<FavoriteKey> items
) {}
