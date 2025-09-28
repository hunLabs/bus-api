package com.example.firstproject.controller;

import com.example.firstproject.dto.BusForm;
import com.example.firstproject.entity.Bus;
import com.example.firstproject.repository.BusRepository;
import com.example.firstproject.service.BusApiService;
import com.example.firstproject.service.BusService;
import com.example.firstproject.service.WeatherApiService;
import com.example.firstproject.util.PlaceNameNormalizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;


import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Controller
@RequiredArgsConstructor
public class BusController {

    private final BusRepository busRepository;
    private final BusApiService busApi;
    private final WeatherApiService weatherApi;
    private final BusService busService;

    @GetMapping("/bus/home")
    public String busHome(Model model) {
        // 1. 터미널 목록 API를 받아서 뷰어 전달
        List<Map<String, String>> terminals = busApi.fetchTerminals();
        log.info("terminals size: {}", terminals.size());
        model.addAttribute("depList", terminals);
        model.addAttribute("arrList", terminals);
        model.addAttribute("today", LocalDate.now().toString());

        // 2. 기상청 격자 좌표 고정값 : 오창
        int nx = 68, ny = 109;
        WeatherApiService.WeatherNow w = weatherApi.getNow(nx, ny);

        // 3. 모델 주입
        model.addAttribute("tmp", w.getTmp()); // 기온
        model.addAttribute("pop", w.getPop()); // 강수확률
        model.addAttribute("skyText", w.skyText()); // 하늘상태
        model.addAttribute("ptyText", w.ptyText()); // 강수형태
        model.addAttribute("fcstTime", w.getFcstTime()); // 예보시각(HHmm)
        model.addAttribute("weatherIcon", weatherApi.getWeatherIcon(w));

        return "buses/home";
    }

    @PostMapping("/bus/create")
    public String createBus(BusForm form) {
        log.info(form.toString());
//        System.out.println(form.toString());
        // 1. DTO를 엔티티로 변환
        Bus bus = form.toEntity();
        log.info(bus.toString());
//        System.out.println(bus.toString());

        // 2. 리파지터리로 엔티티를 DB에 저장
        Bus saved = busRepository.save(bus);
        log.info(saved.toString());
//        System.out.println(saved.toString());
        return "redirect:/bus/" + saved.getId();
    }

    @GetMapping("/bus/{id:\\d+}")
    public String show(@PathVariable Long id, Model model) {
        log.info("id = " + id);
        // 1. id를 조회해 데이터 가져오기
        Bus busEntity = busRepository.findById(id).orElse(null);

        // 2. 모델에 데이터 등록하기
        model.addAttribute("bus", busEntity);

        // 3. 뷰 페이지 반환하기
        return "buses/show";
    }

    @GetMapping("/bus")
    public String index(Model model){
        // 1. 모든 데이터 가져오기
        ArrayList<Bus> busEntityList = new ArrayList<>(busRepository.findAll());

        // 2. 모델에 데이터 등록하기
        model.addAttribute("busList", busEntityList);

        // 3. 뷰 페이지 설정하기
        return "buses/index";
    }

    @GetMapping("/bus/{id}/submit")
    public String submit(@PathVariable Long id, Model model){
        // 수정할 데이터 가져오기
        Bus busEntity = busRepository.findById(id).orElse(null);

        // 모델에 데이터 등록하기
        model.addAttribute("bus", busEntity);

        // 뷰 페이지 설정하기
        return "buses/show";
    }

    @GetMapping({"/bus/api-search", "/bus/show"})
    public String apiSearch(@RequestParam(required = false) String routeId,
                            @RequestParam String depTerminalId,
                            @RequestParam String arrTerminalId,
                            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                            @RequestParam(required = false) LocalDate date,
                            @RequestParam(name="page", defaultValue = "0") int page,
                            @RequestParam(required = false) String time, // HH:mm
                            @RequestParam(required = false) String after, // yyyyMMddHHmm
                            Model model) {

        // 1. 날짜 기본값 : 오늘
        if (date == null) date = LocalDate.now();

        // 2. 외부 API 호출 (내부에서 routeId 찾고 시간표까지 가져옴)
        List<Map<String, Object>> items = busApi.fetch(routeId, depTerminalId, arrTerminalId, date);

        // 3. API 결과를 업서트용 행으로 바꾸고 저장
        List<Map<String, String>> rows = busApi.toUpsertRows(items);
        BusService.UpsertResult r = busService.upsertAllFromApi(rows);
        log.info("[UPSERT] api-search : inserted = {}, updated = {}, skipped = {}",
                r.getInserted(), r.getUpdated(), r.getSkipped());

        // 4. cutoff 계산 : after > time > 오늘이면 now 아니면 0000
        String ymd = date.format(DateTimeFormatter.BASIC_ISO_DATE); // yyyyMMdd
        String cutoff = null;

        if (after != null && after.length() == 12) {
            cutoff = after;
        } else if (time != null && !time.isBlank()) {
            String hhmm = time.replace(":", ""); // HHmm
            if (hhmm.length() == 4) cutoff = ymd + hhmm;
        }
        if (cutoff == null) {
            String today = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
            String hhmm = ymd.equals(today)
                    ? String.format("%02d%02d",
                    LocalTime.now(ZoneId.of("Asia/Seoul")).getHour(),
                    LocalTime.now(ZoneId.of("Asia/Seoul")).getMinute())
                    : "0000";
            cutoff = ymd + hhmm; // yyyyMMddHHmm
        }

        // 5. 서버에서 필터링
        List<Map<String, Object>> filtered = new ArrayList<>();
        for (Map<String, Object> m : items) {
            String dep = String.valueOf(m.get("depPlandTime")); // yyyyMMddHHmm
            if (dep != null && dep.length() == 12 && dep.compareTo(cutoff) >= 0) {
                filtered.add(m);
            }
        }

        // 6. 3개씩 페이지 분할
        final int size = 3;
        int total = filtered.size();
        int totalPages = (int) Math.ceil((double) total / size);
        if (totalPages == 0) totalPages = 1;

        if (page < 0) page = 0;
        if (page >= totalPages) page = totalPages - 1;

        int from = Math.min(page * size, total);
        int to = Math.min(from + size, total);
        List<Map<String, Object>> pageItems = filtered.subList(from, to);

        // 7. 모델 주입 전 정규화 필드 생성
        List<Map<String, Object>> viewItems = new ArrayList<>();
        for (Map<String, Object> m : pageItems) {
            Map<String, Object> v = new HashMap<>(m);

            String depRaw = String.valueOf(m.get("depPlaceNm"));
            String arrRaw = String.valueOf(m.get("arrPlaceNm"));
            String grade = m.get("gradeNm") == null ? "" : String.valueOf(m.get("gradeNm")).trim();

            v.put("depNorm", PlaceNameNormalizer.normalize(depRaw));
            v.put("arrNorm", PlaceNameNormalizer.normalize(arrRaw));
            v.put("gradeNorm", grade);

            viewItems.add(v);
        }

        // 7-1. 모델
        String dateIso = date.format(DateTimeFormatter.ISO_LOCAL_DATE);

        model.addAttribute("apiItems", viewItems);
        model.addAttribute("page", page);
        model.addAttribute("pageDisplay", total == 0 ? null : page + 1);
        model.addAttribute("totalPages", totalPages);
        model.addAttribute("hasPrev", page > 0);
        model.addAttribute("hasNext", (page + 1) * size < total);
        model.addAttribute("prevPage", Math.max(0, page - 1));
        model.addAttribute("nextPage", page + 1);

        // 8. 검색 파라미터 유지
        model.addAttribute("routeId", routeId);
        model.addAttribute("depTerminalId", depTerminalId);
        model.addAttribute("arrTerminalId", arrTerminalId);
        model.addAttribute("isoDate", dateIso);
        model.addAttribute("date", dateIso);

        // 9. 필터값 유지(페이지 이동에도 유지)
        model.addAttribute("after", cutoff);
        model.addAttribute("time", time);

        return "buses/show";
    }

    @PostMapping("/bus/search")
    public String search(
            @RequestParam Map<String, String> params,
            Model model
    ) {
        String depTerm = params.get("depTerm"); // 터미널ID(NAEK...)
        String arrTerm = params.get("arrTerm");
        String depName = params.get("dep");     // 사람이 읽는 이름
        String arrName = params.get("arr");
        String date    = params.get("date");    // yyyy-MM-dd(옵션)

        List<Bus> buses;
        if (depTerm != null && arrTerm != null && !depTerm.isBlank() && !arrTerm.isBlank()) {
            // 폼이 터미널 ID를 보낼 때
            buses = busService.searchByTerminalIds(depTerm, arrTerm, date);
        } else if (depName != null && arrName != null) {
            // 폼이 사람 이름을 보낼 때(이전 방식)
            buses = busService.search(depName, arrName, date);
        } else {
            buses = List.of();
        }

        model.addAttribute("buses", buses);
        model.addAttribute("date",
                (date == null || date.isBlank()) ? LocalDate.now() : LocalDate.parse(date));
        // 화면에서 보여줄 용도로 원본 파라미터도 넣어둡니다
        model.addAttribute("dep", depName != null ? depName : depTerm);
        model.addAttribute("arr", arrName != null ? arrName : arrTerm);

        return "buses/home";
    }
}
