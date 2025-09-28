package com.example.firstproject.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
@ToString
@Entity
@Table(name="bus")

public class Bus {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String depPlace; // 출발지
    private String arrPlace; // 도착지
    private Integer price; // 금액
    private String gradeNm; // 등급

    private LocalTime depTime; // 출발 시간
    private LocalTime arrTime; // 도착 시간

    private Integer duration; // 소요시간
    private LocalDate depDate; // 출발 일자

    public boolean applyUpdatesIfChanged(Integer price, String gradeNm, Integer duration, LocalTime arrTime) {
        boolean changed = false;

        if (price != null && !Objects.equals(this.price, price)) {
            this.price = price;
            changed = true;
        }
        if (gradeNm != null && !Objects.equals(this.gradeNm, gradeNm)) {
            this.gradeNm = gradeNm;
            changed = true;
        }
        if (duration != null && !Objects.equals(this.duration, duration)) {
            this.duration = duration;
            changed = true;
        }
        if (arrTime != null && !Objects.equals(this.arrTime, arrTime)) {
            this.arrTime = arrTime;
            changed = true;
        }
        return changed;
    }

}




