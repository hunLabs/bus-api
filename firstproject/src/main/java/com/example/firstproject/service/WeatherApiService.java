package com.example.firstproject.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;


@Slf4j
@Service
@RequiredArgsConstructor
public class WeatherApiService {

    @Value("${weather.base-url=https://apis.data.go.kr/1360000/VilageFcstInfoService_2.0}")
    private String baseUrl;

    @Value("${weather.service-key}")
    private String serviceKey;

    private final ObjectMapper om = new ObjectMapper();

    private RestTemplate rt() {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(5000);
        f.setReadTimeout(15000);
        return new RestTemplate(f);
    }

    // nx, ny 격자 좌표의 지금에 가장 가까운 1시간 예보
    public WeatherNow getNow(int nx, int ny) {
        // 1. 발표 시각 고르기
        Base bt = pickLatestBaseTime();

        // 2. API 호출하기
        URI uri = UriComponentsBuilder
                .fromHttpUrl(baseUrl.startsWith("//") ? "https:" + baseUrl : baseUrl).path("/getVilageFcst")
                .queryParam("serviceKey", serviceKey)
                .queryParam("pageNo", 1)
                .queryParam("numOfRows", 600)
                .queryParam("dataType", "JSON")
                .queryParam("base_date", bt.dateYmd)
                .queryParam("base_time", bt.timeHmm)
                .queryParam("nx", nx)
                .queryParam("ny", ny)
                .build(serviceKey.contains("%"))
                .toUri();

        try {
            String raw = rt().getForObject(uri, String.class);
            JsonNode items = om.readTree(raw)
                    .path("response").path("body").path("items").path("item");

            if (!items.isArray()) return WeatherNow.empty();

            // 3. 오늘 날짜 + 지금 시각 기준으로 가장 가까운 fcstTime 골라서 4개 카테고리 뽑기
            //    - 4개 카테고리(TMP 기온, SKY 맑음~구름많음~흐림, PTY 비~눈, POP 강수확률)
            String today = LocalDate.now(ZoneId.of("Asia/Seoul")).format(DateTimeFormatter.BASIC_ISO_DATE); // yyyyMMdd
            String targetTime = LocalTime.now(ZoneId.of("Asia/Seoul"))
                    .withMinute(0).withSecond(0).withNano(0)
                    .format(DateTimeFormatter.ofPattern("HHmm"));

            Set<String> want = Set.of("TMP", "SKY", "PTY", "POP");

            String baseTimeSlot = null;
            Map<String, String> val = new HashMap<>();

            // 4. targetTime 이상 중에서 가장 빠른 시각 선택
            for (JsonNode n : items) {
                if (!today.equals(n.path("fcstDate").asText())) continue;
                String ft = n.path("fcstTime").asText();
                String cat = n.path("category").asText();
                if (!want.contains(cat)) continue;

                if (ft.compareTo(targetTime) >= 0 &&
                        (baseTimeSlot == null || ft.compareTo(baseTimeSlot) < 0)) {
                    baseTimeSlot = ft;
                    val.clear();
                }
                if (ft.equals(baseTimeSlot)) {
                    val.put(cat, n.path("fcstValue").asText());
                }
            }

            // 없으면 오늘 중 가능 늦은 시각으로 대체
            if (val.isEmpty()) {
                for (JsonNode n : items) {
                    if (!today.equals(n.path("fcstDate").asText())) continue;
                    String ft = n.path("fcstTime").asText();
                    String cat = n.path("category").asText();
                    if (!want.contains(cat)) continue;

                    if (baseTimeSlot == null || ft.compareTo(baseTimeSlot) > 0) {
                        baseTimeSlot = ft;
                        val.clear();
                    }
                    if (ft.equals(baseTimeSlot)) {
                        val.put(cat, n.path("fcstValue").asText());
                    }
                }
            }

            return WeatherNow.of(
                    parseInt(val.get("TMP"), 0),
                    parseInt(val.get("POP"), 0),
                    val.getOrDefault("SKY", ""),
                    val.getOrDefault("PTY", ""),
                    baseTimeSlot
            );
        } catch (Exception e) {
            log.error("[WEATHER] error", e);
            return WeatherNow.empty();
        }
    }

    // 발표시각(02시, 05시, 08시, 11시, 14시, 17시, 20시, 23시)중 가장 최근
    private Base pickLatestBaseTime() {
        ZoneId KST = ZoneId.of("Asia/Seoul");
        LocalDate d = LocalDate.now(KST);
        int h = LocalTime.now(KST).getHour();

        String t;
        if (h >= 23) t = "2300";
        else if (h >= 20) t = "2000";
        else if (h >= 17) t = "1700";
        else if (h >= 14) t = "1400";
        else if (h >= 11) t = "1100";
        else if (h >= 8) t = "0800";
        else if (h >= 5) t = "0500";
        else if (h >= 2) t = "0200";
        else { // 00~01시는 전날 23시 발표 사용
            t = "2300";
            d = d.minusDays(1);
        }
        return new Base(d.format(DateTimeFormatter.BASIC_ISO_DATE), t);
    }

    private int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s.replaceAll("[^0-9\\-]", ""));
        } catch (Exception e) {
            return def;
        }
    }

    @AllArgsConstructor
    private static class Base {
        String dateYmd;
        String timeHmm;
    }

    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class WeatherNow {
        private int tmp;
        private int pop;
        private String sky;
        private String pty;
        private String fcstTime;

        public static WeatherNow empty() {
            return new WeatherNow(0, 0, "", "", null);
        }

        public static WeatherNow of(int tmp, int pop, String sky, String pty, String ft) {
            return new WeatherNow(tmp, pop, sky, pty, ft);
        }

        public String skyText() {
            if (sky == null) return "";
            switch (sky) {
                case "1": return "맑음";
                case "3": return "구름많음";
                case "4": return "흐림";
                default: return "";
            }
        }

        public String ptyText() {
            if (pty == null) return "";
            switch (pty) {
                case "1": return "비";
                case "2": return "비/눈";
                case "3": return "눈";
                case "5": return "빗방울";
                case "6": return "빗방울눈날림";
                case "7": return "눈날림";
                default: return "없음";
            }
        }
    }

    // 아이콘 매핑
    // sky : 1(맑음), 3(구름많음), 4(흐림)
    // pty : 0(없음), 1(비), 2(비/눈), 3(눈), 5(빗방울), 6(빗방울/눈날림), 7(눈날림)
    // pop : 강수확률(0 ~ 100)

    public String getWeatherIcon(WeatherNow w){
        int sky = parseIntSafe(w.getSky(), 0);
        int pty = parseIntSafe(w.getPty(), 0);
        int pop = w.getPop();
        return getWeatherIcon(sky, pty, pop);
    }

    public String getWeatherIcon(int sky, int pty, int pop) {
        // 낮밤 구분(06시 ~ 18시는 낮)
        int hour = java.time.LocalTime.now(java.time.ZoneId.of("Asia/Seoul")).getHour();
        boolean isDay = (hour >= 6 && hour < 18);

        if (pty != 0) {
            boolean middle = pop >= 40 && pop < 70; // 중
            boolean heavy = pop >= 70; // 강

            switch (pty) {
                case 1: // 비
                case 5: // 빗방울
                    return heavy ? "/images/10_occasional_rain.png"
                            : middle ? "/images/09_rain.png"
                            : "/images/08_showers.png";

                case 2: // 비/눈
                case 6: // 빗방울/눈날림
                    return "/images/13_rain_and_snow.png";

                case 3: // 눈
                case 7: // 눈날림
                    return (heavy || middle) ? "/images/12_occasional_snow.png"
                            : "/images/11_snow.png";
                default:
                    return "/images/07_overcast.png";
            }
        }

        // 강수 없음
        switch (sky) {
            case 1:
                return isDay ? "/images/01_clear_day.png"
                        : "/images/02_clear_night.png";
            case 3:
                return isDay ? "/images/03_partly_cloudy_day.png"
                        : "/images/04_partly_cloudy_night.png";
            case 4:
                return isDay ? "/images/05_mostly_cloudy_day.png"
                        : "/images/06_mostly_cloudy_night.png";
            default:
                return "/images/07_overcast.png";
        }
    }

    private int parseIntSafe(String s, int def) {
        try {
            return Integer.parseInt(String.valueOf(s).trim());
        } catch (Exception e) {
            return def;
        }
    }
}






















