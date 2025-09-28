package com.example.firstproject.service;

import com.example.firstproject.dto.BusForm;
import com.example.firstproject.entity.Bus;
import com.example.firstproject.repository.BusRepository;
import com.example.firstproject.util.PlaceNameNormalizer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class BusService {

    @Autowired private BusRepository busRepository;
    @Autowired private BusApiService busApiService;
    @Autowired private TerminalDirectory terminalDirectory;

    // 날짜 / 시간 포맷(yyyyMMdd, HHmm)
    private static final DateTimeFormatter DATE8 = DateTimeFormatter.BASIC_ISO_DATE; // yyyyMMdd
    private static final DateTimeFormatter TIME4 = DateTimeFormatter.ofPattern("HHmm");

    public List<Bus> index() { return busRepository.findAll(); }

    public Bus show(Long id) { return busRepository.findById(id).orElse(null); }

    public Bus create(BusForm dto) {
        Bus bus = dto.toEntity();
        if (bus.getId() != null) return null;
        return busRepository.save(bus);
    }

    @Transactional
    public List<Bus> createBus(List<BusForm> dtos) {
        List<Bus> busList = dtos.stream().map(BusForm::toEntity).collect(Collectors.toList());
        busList.forEach(busRepository::save);
        return busList;
    }

    // 공공 API + Entity 매핑
    public Optional<Bus> mapFromApiRow(Map<String, String> row){
        // 1. 장소명 표준화
        String depPlace = PlaceNameNormalizer.normalize(row.get("depPlaceNm"));
        String arrPlace = PlaceNameNormalizer.normalize(row.get("arrPlaceNm"));

        // 2. 시간 파싱
        DtPair dep = parseDepPlandTime(row.get("depPlandTime"));
        LocalTime arrTime = parseArrPlandTime(row.get("arrPlandTime"));

        // 3. 숫자 / 문자 정리
        Integer price    = parseIntSafe(row.get("charge"));
        String  gradeNm  = trimOrNull(row.get("gradeNm"));
        Integer duration = parseIntSafe(row.get("duration")); // 분 단위

        // 4. 필수키 검증
        if (isBlank(depPlace) || isBlank(arrPlace) || dep == null || dep.date == null || dep.time == null) {
            log.warn("[SKIP] invalid key fields : dep = '{}', arr = '{}', depPlandTime = '{}'",
                    depPlace, arrPlace, row.get("depPlandTime"));
            return Optional.empty();
        }

        // 5. Entity
        Bus bus = Bus.builder()
                .depPlace(depPlace)
                .arrPlace(arrPlace)
                .depDate(dep.date)
                .depTime(dep.time)
                .arrTime(arrTime)
                .price(price)
                .gradeNm(gradeNm)
                .duration(duration)
                .build();

        log.info("[OK] mapped : {} -> {}, {} {}, price = {}, grade = {}, duration = {}",
                depPlace, arrPlace, dep.date, dep.time, price, gradeNm, duration);

        return Optional.of(bus);
    }

    // yyyyMMddHHmm -> LocalDate, LocalTime
    private DtPair parseDepPlandTime(String s) {
        if (s == null) return null;
        String raw = s.trim();
        if (raw.length() != 12 || !raw.chars().allMatch(Character::isDigit)) {
            log.warn("[SKIP] depPlandTime invalid : '{}'", s);
            return null;
        }
        String ymd = raw.substring(0, 8); // yyyyMMdd
        String hm  = raw.substring(8);    // HHmm

        LocalDate date = LocalDate.parse(ymd, DATE8);

        // "2400" → 다음날 00:00
        if ("2400".equals(hm)) return new DtPair(date.plusDays(1), LocalTime.MIDNIGHT);

        LocalTime time = LocalTime.parse(hm, TIME4);
        return new DtPair(date, time);
    }

    // arrPlandTime은 없을 수 있으므로 있을 때만
    private LocalTime parseArrPlandTime(String s){
        if (s == null || s.isBlank()) return null;
        String raw = s.trim();

        if (raw.length() == 12 && raw.chars().allMatch(Character::isDigit)) {
            String hm = raw.substring(8); // HHmm
            if ("2400".equals(hm)) return LocalTime.MIDNIGHT;
            return LocalTime.parse(hm, TIME4);
        }
        if (raw.length() == 4 && raw.chars().allMatch(Character::isDigit)) {
            if ("2400".equals(raw)) return LocalTime.MIDNIGHT;
            return LocalTime.parse(raw, TIME4);
        }
        log.warn("[INFO] arrPlandTime unparsable -> keep null : '{}'", s);
        return null;
    }

    private Integer parseIntSafe(String s){
        if (s == null) return null;
        String digits = s.replaceAll("\\D", "");
        return digits.isEmpty() ? null : Integer.valueOf(digits);
    }
    private String  trimOrNull(String s) { if (s == null) return null; String t = s.trim(); return t.isEmpty()? null:t; }
    private boolean isBlank(String s)     { return s == null || s.isBlank(); }

    private static final class DtPair {
        final LocalDate date; final LocalTime time;
        DtPair(LocalDate d, LocalTime t) { this.date = d; this.time = t; }
    }

    // 검색(캐시 - 어사이드)
    public List<Bus> search(String dep, String arr, String dateStr) {
        LocalDate date = (dateStr == null || dateStr.isBlank())
                ? LocalDate.now() : LocalDate.parse(dateStr); // yyyy-MM-dd

        // 1. DB 우선 조회
        List<Bus> first = busRepository
                .findAllByDepPlaceAndArrPlaceAndDepDateOrderByDepTime(dep, arr, date);
        if (!first.isEmpty()) {
            log.info("[CACHE] hit : {} -> {} ({}) rows = {}", dep, arr, date, first.size());
            return first;
        }

        // 2. 캐시 미스 → 터미널ID 변환
        String depId = terminalDirectory.findIdByName(dep).orElse(null);
        String arrId = terminalDirectory.findIdByName(arr).orElse(null);
        if (depId == null || arrId == null) {
            log.warn("[CACHE] miss but terminal id not found : dep = '{}', arr = '{}'", dep, arr);
            return List.of();
        }

        // 3. 공공 API 호출 → 업서트
        List<Map<String, String>> rows = busApiService.fetchForUpsert(null, depId, arrId, date);
        UpsertResult r = upsertAllFromApi(rows);
        log.info("[CACHE] miss -> synced: inserted={}, updated={}, skipped={}",
                r.getInserted(), r.getUpdated(), r.getSkipped());

        // 4. 다시 DB 조회
        return busRepository
                .findAllByDepPlaceAndArrPlaceAndDepDateOrderByDepTime(dep, arr, date);
    }

    // 업서트
    @Transactional
    public UpsertResult upsertAllFromApi(List<Map<String, String>> rows) {
        UpsertResult res = new UpsertResult();
        if (rows == null || rows.isEmpty()) return res;

        for (Map<String, String> row : rows) {
            try {
                Optional<Bus> mapped = mapFromApiRow(row);
                if (mapped.isEmpty()) { res.incSkipped(); continue; }
                Bus incoming = mapped.get();

                // 동일 키 존재 여부
                Optional<Bus> existingOpt =
                        busRepository.findByDepPlaceAndArrPlaceAndDepDateAndDepTime(
                                incoming.getDepPlace(), incoming.getArrPlace(),
                                incoming.getDepDate(), incoming.getDepTime()
                        );

                if (existingOpt.isPresent()) {
                    Bus existing = existingOpt.get();
                    boolean changed = existing.applyUpdatesIfChanged(
                            incoming.getPrice(), incoming.getGradeNm(),
                            incoming.getDuration(), incoming.getArrTime()
                    );
                    if (changed) {
                        busRepository.save(existing);
                        res.incUpdated();
                    } else {
                        log.debug("[UPSERT] no change: {} -> {}, {} {}",
                                incoming.getDepPlace(), incoming.getArrPlace(),
                                incoming.getDepDate(), incoming.getDepTime());
                    }
                } else {
                    busRepository.save(incoming);
                    res.incInserted();
                }

            } catch (DataIntegrityViolationException dup) {
                // UNIQUE 충돌 시: 재조회 후 UPDATE 폴백
                try {
                    Optional<Bus> mapped = mapFromApiRow(row);
                    if (mapped.isPresent()) {
                        Bus incoming = mapped.get();
                        Optional<Bus> ex2 =
                                busRepository.findByDepPlaceAndArrPlaceAndDepDateAndDepTime(
                                        incoming.getDepPlace(), incoming.getArrPlace(),
                                        incoming.getDepDate(), incoming.getDepTime()
                                );
                        if (ex2.isPresent()) {
                            Bus existing = ex2.get();
                            boolean changed = existing.applyUpdatesIfChanged(
                                    incoming.getPrice(), incoming.getGradeNm(),
                                    incoming.getDuration(), incoming.getArrTime()
                            );
                            if (changed) {
                                busRepository.save(existing);
                                res.incUpdated();
                            } else {
                                log.debug("[UPSERT] no change (dup): {} -> {}, {} {}",
                                        incoming.getDepPlace(), incoming.getArrPlace(),
                                        incoming.getDepDate(), incoming.getDepTime());
                            }
                        }
                    } else {
                        res.incSkipped();
                    }
                } catch (Exception e) {
                    res.incSkipped();
                }
            } catch (Exception e) {
                // 파싱 오류 등은 skip
                res.incSkipped();
                log.warn("[UPSERT] row skipped due to error : {}", e.getMessage());
            }
        }

        log.info("[SUMMARY] insert = {}, update = {}, skip = {}",
                res.getInserted(), res.getUpdated(), res.getSkipped());
        return res;
    }

    // 결과 요약
    public static class UpsertResult {
        private int inserted;
        private int updated;
        private int skipped;

        public int getInserted() { return inserted; }
        public int getUpdated()  { return updated; }
        public int getSkipped()  { return skipped; }

        void incInserted() { inserted++; }
        void incUpdated()  { updated++; }
        void incSkipped()  { skipped++; }
    }

    public List<Bus> searchByTerminalIds(String depTerm, String arrTerm, String dateStr) {
        LocalDate date = (dateStr == null || dateStr.isBlank())
                ? LocalDate.now()
                : LocalDate.parse(dateStr); // yyyy-MM-dd

        // 1. 먼저 API를 최소 호출로 이름을 알아냅니다 (캐시 조회에도 필요)
        //    가장 안전한 방법 : 공공API rows에서 dep/arr 이름을 얻음
        List<Map<String, String>> rows = busApiService.fetchForUpsert(null, depTerm, arrTerm, date);
        if (rows.isEmpty()) {
            log.warn("[CACHE] miss && API empty : depTerm = {}, arrTerm = {}, date = {}", depTerm, arrTerm, date);
            return List.of();
        }
        String depName = PlaceNameNormalizer.normalize(rows.get(0).get("depPlaceNm"));
        String arrName = PlaceNameNormalizer.normalize(rows.get(0).get("arrPlaceNm"));

        // 2. 먼저 DB 캐시 조회
        List<Bus> cached = busRepository
                .findAllByDepPlaceAndArrPlaceAndDepDateOrderByDepTime(depName, arrName, date);
        if (!cached.isEmpty()) {
            log.info("[CACHE] hit(ids) : {}({}) -> {}({}) {} rows = {}",
                    depName, depTerm, arrName, arrTerm, date, cached.size());
            return cached;
        }

        // 3. 캐시 미스 → 업서트 실행
        UpsertResult r = upsertAllFromApi(rows);
        log.info("[CACHE] miss(ids) -> synced: inserted = {}, updated = {}, skipped = {}",
                r.getInserted(), r.getUpdated(), r.getSkipped());

        // 4. 다시 DB에서 조회
        return busRepository
                .findAllByDepPlaceAndArrPlaceAndDepDateOrderByDepTime(depName, arrName, date);
    }
}
