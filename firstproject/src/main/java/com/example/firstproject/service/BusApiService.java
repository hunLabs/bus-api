package com.example.firstproject.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.*;


@Slf4j
@Service
@RequiredArgsConstructor
public class BusApiService {

    @Value("${busapi.base-url:https://apis.data.go.kr/1613000/ExpBusInfoService}")
    private String baseUrl;

    @Value("${busapi.service-key:}") // ← 기본값 빈 문자열로 (없어도 부팅되게)
    private String serviceKey;

    private boolean missingKey() {
        if (serviceKey == null || serviceKey.isBlank()) {
            log.warn("[BUS API] service-key is empty. Skip external call.");
            return true;
        }
        return false;
    }

    private static final DateTimeFormatter YYYYMMDD = DateTimeFormatter.ofPattern("yyyyMMdd");

    private RestTemplate newRt() {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(5000);
        f.setReadTimeout(15000);
        return new RestTemplate(f);
    }

    @SuppressWarnings("unchecked")
    public List<Map<String,Object>> fetch(String routeId,
                                          String depTerminalId,
                                          String arrTerminalId,
                                          LocalDate date) {
        if (missingKey()) return List.of();

        String ymd = (date != null ? date : LocalDate.now()).format(YYYYMMDD);

        // 1. routeId가 "실제로" 주어진 경우에만 노선ID 기반 조회 시도
        if (hasText(routeId)) {
            List<Map<String,Object>> r = callSchInfoByRoute(routeId, ymd);
            if (!r.isEmpty()) return sortAndDecorate(r);
        }

        // 2. 기본: 출/도착 터미널 기반 조회
        if (hasText(depTerminalId) && hasText(arrTerminalId)) {
            List<Map<String,Object>> r = callSchInfoByTerminals(depTerminalId, arrTerminalId, ymd);
            if (!r.isEmpty()) return sortAndDecorate(r);
        }
        return List.of();
    }

    private URI buildUri(String path, Map<String,String> params) {
        UriComponentsBuilder b = UriComponentsBuilder.fromHttpUrl(baseUrl).path(path);
        for (Map.Entry<String,String> e : params.entrySet()) {
            b.queryParam(e.getKey(), e.getValue());
        }
        // 서비스키 자동 인코딩 판단
        boolean keyLooksEncoded = serviceKey.contains("%");
        b.queryParam("serviceKey", serviceKey);
        b.queryParam("_type", "json");
        b.queryParam("numOfRows", "200");

        URI uri = keyLooksEncoded ? b.build(true).toUri() : b.encode().build().toUri();
        return uri;
    }

    private List<Map<String,Object>> callSchInfoByRoute(String routeId, String ymd) {
        Map<String,String> q = new LinkedHashMap<>();
        q.put("routeId", routeId);
        q.put("depPlandTime", ymd);

        URI uri = buildUri("/getExpBusSchInfo", q);
        return callJsonAndExtract(uri);
    }

    private List<Map<String,Object>> callSchInfoByTerminals(String dep, String arr, String ymd) {
        Map<String,String> q = new LinkedHashMap<>();
        q.put("depTerminalId", dep);
        q.put("arrTerminalId", arr);
        q.put("depPlandTime", ymd);

        URI uri = buildUri("/getStrtpntAlocFndExpbusInfo", q);
        return callJsonAndExtract(uri);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String,Object>> callJsonAndExtract(URI uri) {
        try {
            log.info("[BUS API] GET {}", uri);
            RestTemplate rt = newRt();

            String raw = rt.getForObject(uri, String.class);
            if (raw == null) return List.of();

            String trimmed = raw.trim();
            if (!trimmed.startsWith("{")) {
                log.error("[BUS API] Not JSON. First 300 bytes : \n{}",
                        trimmed.substring(0, Math.min(300, trimmed.length())));
                return List.of();
            }

            Map<String,Object> root = new ObjectMapper().readValue(raw, Map.class);
            Map<String,Object> response = (Map<String,Object>) root.get("response");
            if (response == null) return List.of();

            Map<String,Object> header = (Map<String,Object>) response.get("header");
            if (header != null) {
                log.info("[BUS API] resultCode = {}, resultMsg = {}",
                        header.get("resultCode"), header.get("resultMsg"));
            }

            Map<String,Object> body = (Map<String,Object>) response.get("body");
            if (body == null) return List.of();

            Object total = body.get("totalCount");
            log.info("[BUS API] totalCount = {}", total);

            Object itemsObj = body.get("items");
            if (itemsObj == null) return List.of();

            if (itemsObj instanceof Map<?,?> m) {
                Object itemObj = m.get("item");
                if (itemObj instanceof List<?> list) {
                    List<Map<String,Object>> out = new ArrayList<>();
                    for (Object o : list) if (o instanceof Map<?,?> mm) out.add(pickFields((Map<String,Object>) mm));
                    return out;
                } else if (itemObj instanceof Map<?,?> one) {
                    return List.of(pickFields((Map<String,Object>) one));
                } else if (itemObj instanceof String s && s.isBlank()) {
                    log.info("[BUS API] items.item is blank string (no results)");
                    return List.of();
                }
            } else if (itemsObj instanceof String s && s.isBlank()) {
                log.info("[BUS API] items is empty string (no results)");
                return List.of();
            }

            // 예외
            log.warn("[BUS API] Unexpected items structure : {}", itemsObj.getClass());
            return List.of();
        } catch (Exception e) {
            log.error("[BUS API] error", e);
            return List.of();
        }
    }

    private List<Map<String,Object>> sortAndDecorate(List<Map<String,Object>> list) {
        // 1. 형식 이상치 제거 + 정렬
        list.removeIf(r -> String.valueOf(r.get("depPlandTime")).length() < 12);
        list.sort(Comparator.comparing(r -> String.valueOf(r.get("depPlandTime"))));

        // 2. 중복 제거 (LinkedHashSet으로 순서 유지)
        Set<String> seen = new LinkedHashSet<>();
        List<Map<String,Object>> deduped = new ArrayList<>();
        for (Map<String,Object> r : list) {
            String key = String.join("|",
                    str(r.get("depPlaceNm")),
                    str(r.get("arrPlaceNm")),
                    str(r.get("depPlandTime")), // yyyyMMddHHmm (원본)
                    str(r.get("arrPlandTime")),
                    str(r.get("gradeNm")),
                    String.valueOf(num(r.get("charge")))
            );
            if (seen.add(key)) {
                deduped.add(r);
            }
        }

        // 3. 표시용 필드 보강 (HH:mm, duration 등)
        for (Map<String,Object> m : deduped) {
            String depRaw = str(m.get("depPlandTime"));
            String arrRaw = str(m.get("arrPlandTime"));
            m.put("depHHmm", toHHmm(depRaw));
            m.put("arrHHmm", toHHmm(arrRaw));
            m.put("duration", minutesBetween(depRaw, arrRaw));
        }
        return deduped;
    }

    private int minutesBetween(String depRaw, String arrRaw) {
        try {
            if (depRaw == null || depRaw.length() < 12 ||
                    arrRaw == null || arrRaw.length() < 12) return 0;

            DateTimeFormatter f = DateTimeFormatter.ofPattern("yyyyMMddHHmm");
            LocalDateTime dep = LocalDateTime.parse(depRaw, f);
            LocalDateTime arr = LocalDateTime.parse(arrRaw, f);
            long mins = Duration.between(dep, arr).toMinutes();
            return (int) Math.max(0, mins);
        } catch (Exception e) {
            return 0;
        }
    }

    private Map<String,Object> pickFields(Map<String,Object> n) {
        Map<String,Object> m = new LinkedHashMap<>();
        String depRaw = str(n.get("depPlandTime"));
        String arrRaw = str(n.get("arrPlandTime"));

        m.put("routeId", str(n.get("routeId")));
        m.put("depPlaceNm", str(n.get("depPlaceNm")));
        m.put("arrPlaceNm", str(n.get("arrPlaceNm")));
        m.put("gradeNm", str(n.get("gradeNm")));
        m.put("charge", num(n.get("charge")));
        m.put("depPlandTime", str(n.get("depPlandTime")));
        m.put("arrPlandTime", str(n.get("arrPlandTime")));

        // HH:mm
        m.put("depHHmm", toHHmm(depRaw));
        m.put("arrHHmm", toHHmm(arrRaw));

        // 소요시간
        m.put("duration", minutesBetween(depRaw, arrRaw));
        return m;
    }

    private String str(Object o) { return o == null ? "" : String.valueOf(o); }

    private int num(Object o) {
        try {
            if (o == null) return 0;
            if (o instanceof Number n) return n.intValue();
            return Integer.parseInt(String.valueOf(o));
        } catch (Exception e) { return 0; }
    }

    private String toHHmm(String ymdHM) {
        if (ymdHM == null || ymdHM.length() < 12) return "";
        return ymdHM.substring(8,10) + ":" + ymdHM.substring(10,12);
    }

    private boolean hasText(String s) { return s != null && !s.trim().isEmpty(); }

    @SuppressWarnings("unchecked")
    public List<Map<String, String>> fetchTerminals() {
        if (missingKey()) return List.of();

        try{
            URI uri = UriComponentsBuilder
                    .fromHttpUrl(baseUrl).path("/getExpBusTrminlList")
                    .queryParam("serviceKey", serviceKey)
                    .queryParam("_type", "json")
                    .queryParam("numOfRows", 300)
                    .queryParam("pageNo", 1)
                    .build(serviceKey.contains("%"))
                    .toUri();

            log.info("[BUS API] GET {}", uri);

            RestTemplate rt = newRt();
            String raw = rt.getForObject(uri, String.class);
            if (raw == null) return List.of();

            String trimmed = raw.trim();
            if (!trimmed.startsWith("{")){
                log.error("[BUS API] Not JSON. First 300 bytes : \n{}",
                        trimmed.substring(0,Math.min(300, trimmed.length())));
                return List.of();
            }

            Map<String, Object> root = new ObjectMapper().readValue(raw, Map.class);
            Map<String, Object> response = (Map<String, Object>) root.get("response");
            if (response == null) return List.of();

            Map<String, Object> header = (Map<String, Object>) response.get("header");
            if (header != null) {
                log.info("[BUS API] term resultCode = {}, resultMsg = {}",
                        header.get("resultCode"), header.get("resultMsg"));
            }

            Map<String, Object> body = (Map<String, Object>) response.get("body");
            if (body == null) return List.of();

            Object itemsObj = body.get("items");
            if (!(itemsObj instanceof Map<?,?> items)) return List.of();

            Object itemObj = items.get("item");
            List<Map<String, String>> out = new ArrayList<>();

            if (itemObj instanceof List<?> list) {
                for (Object o : list) {
                    if (o instanceof Map<?,?> m) {
                        String id = String.valueOf(m.get("terminalId"));
                        String nm = String.valueOf(m.get("terminalNm"));
                        if (id != null && !id.isBlank()) {
                            Map<String, String> row = new LinkedHashMap<>();
                            row.put("terminalId", id);
                            row.put("terminalNm", nm);
                            out.add(row);
                        }
                    }
                }
            } else if (itemObj instanceof Map<?, ?> one) {
                String id = String.valueOf(((Map<?,?>)one).get("terminalId"));
                String nm = String.valueOf(((Map<?,?>)one).get("terminalNm"));
                if (id != null && !id.isBlank()) {
                    Map<String, String> row = new LinkedHashMap<>();
                    row.put("terminalId", id);
                    row.put("terminalNm", nm);
                    out.add(row);
                }
            } else if (itemObj instanceof String s && s.isBlank()) {
                log.info("[BUS API] terminals : empty");
                return List.of();
            }

            // 이름순 정렬
            out.sort(Comparator.comparing(m -> m.get("terminalNm"), String.CASE_INSENSITIVE_ORDER));
            return out;

        } catch (Exception e) {
            log.error("[BUS API] terminals error", e);
            return List.of();
        }
    }

    public List<Map<String, String>> toUpsertRows(List<Map<String, Object>> apiList) {
        List<Map<String, String>> rows = new ArrayList<>();
        for (Map<String, Object> src : apiList) {
            Map<String, String> m = new LinkedHashMap<>();
            m.put("depPlaceNm", String.valueOf(src.getOrDefault("depPlaceNm", "")));
            m.put("arrPlaceNm", String.valueOf(src.getOrDefault("arrPlaceNm", "")));
            m.put("depPlandTime", String.valueOf(src.getOrDefault("depPlandTime", "")));
            m.put("arrPlandTime", String.valueOf(src.getOrDefault("arrPlandTime", "")));
            m.put("charge", String.valueOf(src.getOrDefault("charge", "")));
            m.put("gradeNm", String.valueOf(src.getOrDefault("gradeNm", "")));
            m.put("duration", String.valueOf(src.getOrDefault("duration", "")));
            rows.add(m);
        }
        return rows;
    }

    public List<Map<String, String>> fetchForUpsert(
            String routeId, String depTerminalId, String arrTerminalId, LocalDate date
    ){
        List<Map<String, Object>> raw = fetch(routeId, depTerminalId, arrTerminalId, date);
        return toUpsertRows(raw);
    }
}
