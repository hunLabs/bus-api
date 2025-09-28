package com.example.firstproject.api;

import com.example.firstproject.dto.FavoriteBatchExistsRequest;
import com.example.firstproject.dto.FavoriteCreateRequest;
import com.example.firstproject.dto.FavoriteRes;
import com.example.firstproject.entity.Favorite;
import com.example.firstproject.service.FavoriteService;
import com.example.firstproject.web.OwnerContextHolder;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.example.firstproject.dto.FavoriteKey;

import java.util.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/favorites")
public class FavoriteApiController {

    private final FavoriteService favoriteService;

    // 편의 메서드
    private String ownerKey()  { return OwnerContextHolder.currentOwnerKey(); }
    private String ownerType() { return OwnerContextHolder.currentOwnerType(); }

    @PostMapping
    public ResponseEntity<FavoriteRes> create(@Valid @RequestBody FavoriteCreateRequest req){
        Favorite saved = favoriteService.upsert(ownerKey(), ownerType(),
                req.depPlace(), req.arrPlace(), req.label());
        return ResponseEntity.ok(FavoriteRes.from(saved));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        favoriteService.delete(id, ownerKey(), ownerType());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/touch")
    public ResponseEntity<Void> touch(@PathVariable Long id) {
        favoriteService.touchUsage(id, ownerKey(), ownerType());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/exists")
    public Map<String, Object> exists(@RequestParam String dep, @RequestParam String arr) {
        return Map.of("exists", favoriteService.exists(ownerKey(), ownerType(), dep, arr));
    }

    @GetMapping("/find")
    public ResponseEntity<FavoriteRes> findOne(@RequestParam String dep, @RequestParam String arr) {
        return favoriteService.findOne(ownerKey(), ownerType(), dep, arr)
                .map(f -> ResponseEntity.ok(FavoriteRes.from(f)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/batch-exists")
    public Map<String, Object> batchExists(@RequestBody FavoriteBatchExistsRequest req) {
        String ok = ownerKey();
        String ot = ownerType();

        List<Map<String, Object>> results = new ArrayList<>();

        List<FavoriteKey> items =
                (req == null || req.items() == null)
                        ? java.util.Collections.<FavoriteKey>emptyList()
                        : req.items();

        for (FavoriteKey it : items) {
            String dep = it.depPlace();
            String arr = it.arrPlace();

            var opt = favoriteService.findOne(ok, ot, dep, arr);

            Map<String, Object> row = new HashMap<>();
            row.put("depPlace", dep);
            row.put("arrPlace", arr);
            row.put("exists", opt.isPresent());
            row.put("id", opt.map(Favorite::getId).orElse(null)); // HashMap이라 null OK
            results.add(row);
        }

        return Map.of("results", results);
    }


}
