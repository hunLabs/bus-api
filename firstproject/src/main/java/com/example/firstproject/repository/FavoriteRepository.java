package com.example.firstproject.repository;

import com.example.firstproject.entity.Favorite;
import com.example.firstproject.web.OwnerType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface FavoriteRepository extends JpaRepository<Favorite, Long> {

    // 사용량/최근 사용 갱신
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
           update Favorite f
              set f.lastUsedAt = :now
            where f.id = :id
              and f.ownerKey = :ownerKey
              and f.ownerType = :ownerType
           """)
    int touchLastUsedAt(Long id, String ownerKey, OwnerType ownerType, java.time.LocalDateTime now);

    // 소유자 + id 단건 조회
    Optional<Favorite> findByIdAndOwnerKeyAndOwnerType(Long id, String ownerKey, OwnerType ownerType);

    // dep/arr 기준 존재 여부
    boolean existsByOwnerKeyAndOwnerTypeAndDepPlaceAndArrPlace(
            String ownerKey, OwnerType ownerType, String depPlace, String arrPlace
    );

    // dep/arr 기준 단건 조회
    Optional<Favorite> findByOwnerKeyAndOwnerTypeAndDepPlaceAndArrPlace(
            String ownerKey, OwnerType ownerType, String depPlace, String arrPlace
    );

    // 목록 + 검색
    @Query("""
        select f from Favorite f
        where f.ownerKey = :ownerKey
          and f.ownerType = :ownerType
          and (
               :q is null or :q = ''
            or lower(f.label)    like lower(concat('%', :q, '%'))
            or lower(f.depPlace) like lower(concat('%', :q, '%'))
            or lower(f.arrPlace) like lower(concat('%', :q, '%'))
          )
        """)
    Page<Favorite> searchByOwnerAndKeyword(String ownerKey, OwnerType ownerType, String q, Pageable pageable);
}
