package com.example.firstproject.service;

import com.example.firstproject.util.PlaceNameNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
public class TerminalDirectory {

    private final BusApiService busApiService;
    private final Map<String, String> nameToId = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        // 부팅 시 공공 API에서 터미널 목록 받아 캐싱
        busApiService.fetchTerminals().forEach(row -> {
            String nm = PlaceNameNormalizer.normalize(row.get("terminalNm"));
            String id = row.get("terminalId");
            if (nm != null && !nm.isBlank() && id != null && !id.isBlank()) {
                nameToId.put(nm, id);
            }
        });
    }

    public Optional<String> findIdByName(String name) {
        if (name == null) return Optional.empty();
        String key = PlaceNameNormalizer.normalize(name);
        return Optional.ofNullable(nameToId.get(key));
    }
}
