package com.example.firstproject.service;

import com.example.firstproject.entity.Favorite;
import com.example.firstproject.repository.FavoriteRepository;
import com.example.firstproject.web.OwnerType;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class FavoriteService {

    private final FavoriteRepository repo;

    private String norm(String s) {
             return (s == null) ? null : com.example.firstproject.util.PlaceNameNormalizer.normalize(s);
        }

    // 문자열 ownerType -> Enum 변환
    private OwnerType parseOwnerType(String s) {
        try {
            return (s == null || s.isBlank()) ? OwnerType.GUEST : OwnerType.valueOf(s);
        } catch (Exception e) {
            return OwnerType.GUEST;
        }
    }

    // 즐겨찾기 목록(검색 + 정렬 + 페이지네이션)
    public Page<Favorite> list(String ownerKey, String ownerType, @Nullable String q,
                               @Nullable String sort, int page, int size) {

        Sort sortSpec = switch (sort == null ? "recent" : sort) {
            case "most-used" -> Sort.by(
                    Sort.Order.desc("lastUsedAt"),
                    Sort.Order.desc("id")
            );
            case "alpha" -> Sort.by(
                    Sort.Order.asc("depPlace"),
                    Sort.Order.asc("arrPlace"),
                    Sort.Order.asc("label"),
                    Sort.Order.asc("id")
            );
            default -> Sort.by(
                    Sort.Order.desc("lastUsedAt"),
                    Sort.Order.desc("id")
            );
        };

        Pageable pageable = PageRequest.of(Math.max(0, page), Math.max(1, size), sortSpec);
        return repo.searchByOwnerAndKeyword(ownerKey, parseOwnerType(ownerType), q, pageable);
    }

    // dep→arr 기준 upsert (이미 있으면 반환, 없으면 생성)
    @Transactional
    public Favorite upsert(String ownerKey, String ownerType,
                           String depPlace, String arrPlace,
                           @Nullable String label) {

        String depN = norm(depPlace);
        String arrN = norm(arrPlace);
        OwnerType ot = parseOwnerType(ownerType);

        return repo.findByOwnerKeyAndOwnerTypeAndDepPlaceAndArrPlace(ownerKey, ot, depN, arrN)
                .orElseGet(() -> {
                    try {
                        Favorite f = Favorite.create(ownerKey, ownerType, depN, arrN, label);
                        return repo.save(f);
                    } catch (DataIntegrityViolationException clash) {
                        // 동시성으로 누가 먼저 넣은 경우 → 다시 조회해서 반환
                        return repo.findByOwnerKeyAndOwnerTypeAndDepPlaceAndArrPlace(ownerKey, ot, depN, arrN)
                                .orElseThrow();
                    }
                });
    }

    // 삭제 (소유자 검증 포함)
    @Transactional
    public void delete(Long id, String ownerKey, String ownerType) {
        Favorite f = repo.findByIdAndOwnerKeyAndOwnerType(id, ownerKey, parseOwnerType(ownerType))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "즐겨찾기를 찾을 수 없습니다."));
        repo.delete(f);
    }

    // 사용량/최근 사용 갱신
    @Transactional
    public void touchUsage(Long id, String ownerKey, String ownerType) {
        OwnerType ot = parseOwnerType(ownerType);
        int updated = repo.touchLastUsedAt(id, ownerKey, ot, java.time.LocalDateTime.now());
        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "즐겨찾기를 찾을 수 없습니다.");
        }
    }

    // 존재 여부(빠른 체크)
    public boolean exists(String ownerKey, String ownerType, String depPlace, String arrPlace) {
        return repo.existsByOwnerKeyAndOwnerTypeAndDepPlaceAndArrPlace(
                ownerKey, parseOwnerType(ownerType), norm(depPlace), norm(arrPlace)
        );
    }

    // 단건 조회
    public Optional<Favorite> findOne(String ownerKey, String ownerType, String depPlace, String arrPlace) {
        return repo.findByOwnerKeyAndOwnerTypeAndDepPlaceAndArrPlace(
                ownerKey, parseOwnerType(ownerType), norm(depPlace), norm(arrPlace)
        );
    }
}
