package com.example.firstproject.dto;

import com.example.firstproject.entity.Favorite;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class FavoriteRes {
    private Long id;
    private String depPlace;
    private String arrPlace;

    private String gradeNm;
    private String timeFrom;
    private String timeTo;

    private String label;
    private Integer lastUsedAt;
    private LocalDateTime updatedAt;
    private LocalDateTime createdAt;

    // Entity -> DTO 변환
    public static FavoriteRes from(Favorite f) {
        return FavoriteRes.builder()
                .id(f.getId())
                .depPlace(f.getDepPlace())
                .arrPlace(f.getArrPlace())
                .gradeNm(null)
                .timeFrom(null)
                .timeTo(null)
                .label(f.getLabel())
                .lastUsedAt(f.getUsageCount())
                .updatedAt(f.getUpdatedAt())
                .createdAt(f.getCreatedAt())
                .build();
    }
}
