package com.example.firstproject.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class BusRowReq {
    private String depPlaceNm; // 출발지
    private String arrPlaceNm; // 도착지
    private String depPlandTime; // yyyyMMddHHmm
    private String arrPlandTime; // yyyyMMddHHmm
    private String charge; // "12,800" 같은 문자열
    private String gradeNm; // 등급
    private String duration; // 소요 시간
}
