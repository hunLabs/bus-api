package com.example.firstproject.entity;

import com.example.firstproject.web.OwnerType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.time.LocalTime;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
@Entity
@Table(
        name = "favorite",
        indexes = {
                @Index(name = "idx_favorite_owner", columnList = "owner_key")
        }
)

public class Favorite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_key", nullable = false, length = 64)
    private String ownerKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "owner_type", nullable = false, length = 10)
    private OwnerType ownerType; // Guest

    @Column(name = "dep_place", nullable = false, length = 100)
    private String depPlace;

    @Column(name = "arr_place", nullable = false, length = 100)
    private String arrPlace;

    @Column(name = "grade_nm", nullable = false, length = 50)
    private String gradeNm;

    @Column(name = "time_from")
    private LocalTime timeFrom;

    @Column(name = "time_to")
    private LocalTime timeTo;

    @Column(name = "label", length = 100)
    private String label;

    @Column(name = "usage_count", nullable = false)
    private Integer usageCount;

    @Column(name = "last_used_at")
    private LocalDateTime lastUsedAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public void fillDefaultsForUniq() {
        if (gradeNm == null) gradeNm = "";
        if (timeFrom == null) timeFrom = LocalTime.MIDNIGHT;
        if (timeTo == null) timeTo = LocalTime.MIDNIGHT;
        if (usageCount == null) usageCount = 0;
    }

    public static Favorite create(String ownerKey, String ownerType,
                                  String depPlace, String arrPlace,
                                  String label) {
        Favorite f = new Favorite(); // 같은 클래스 내부이므로 protected 생성자 호출 OK
        f.ownerKey   = ownerKey;
        f.ownerType  = OwnerType.valueOf(ownerType); // 문자열 → enum (예: "GUEST")
        f.depPlace   = depPlace;
        f.arrPlace   = arrPlace;
        f.label      = (label == null ? "" : label.trim());

        // 기본값
        f.usageCount = 0;
        f.lastUsedAt = null;

        // (엔티티에 nullable=false로 남아있다면) 안전한 기본값 채우기
        if (f.gradeNm  == null) f.gradeNm  = "";
        if (f.timeFrom == null) f.timeFrom = java.time.LocalTime.MIDNIGHT;
        if (f.timeTo   == null) f.timeTo   = java.time.LocalTime.MIDNIGHT;

        return f;
    }


}
