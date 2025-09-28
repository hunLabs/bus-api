package com.example.firstproject.dto;

import com.example.firstproject.entity.Bus;
import lombok.AllArgsConstructor;
import lombok.ToString;

import java.time.format.DateTimeFormatter;

@AllArgsConstructor
@ToString
public class BusForm {
    private String depPlace; // 출발지
    private String arrPlace; // 도착지
    private Integer price; // 금액
    private String gradeNm; // 등급
    private String depTime; // 출발 시간
    private String arrTime; // 도착 시간
    private Integer duration; // 소요시간

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private java.time.LocalTime parseTime(String t){
        if (t == null || t.isBlank()) return null;
        // "HH:mm" 또는 "HH:mm:ss" 모두 허용
        return (t.length() == 5) ? java.time.LocalTime.parse(t, HH_MM)
                                 : java.time.LocalTime.parse(t);
    }

    public Bus toEntity() {
        return Bus.builder()
                .depPlace(depPlace)
                .arrPlace(arrPlace)
                .price(price)
                .gradeNm(gradeNm)
                .depTime(parseTime(depTime))
                .arrTime(parseTime(arrTime))
                .duration(duration)
                .build();
    }
}
