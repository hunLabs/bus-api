package com.example.firstproject.api;

import com.example.firstproject.dto.BusForm;
import com.example.firstproject.dto.BusRowReq;
import com.example.firstproject.entity.Bus;
import com.example.firstproject.service.BusApiService;
import com.example.firstproject.service.BusService;
import com.example.firstproject.service.BusService.UpsertResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@RequestMapping("/api/buses")
@RestController
public class BusApiController {

    @Autowired
    private BusService busService;

    @Autowired
    private BusApiService busApiService;

    // Post /api/buses/upsert
    @PostMapping("/upsert")
    public ResponseEntity<UpsertResult> upsert (@RequestBody List<BusRowReq> body) {
        // DTO -> Map<String, String> 변환
        List<Map<String, String>> rows = body.stream().map(r -> {
            Map<String, String> m = new HashMap<>();
            m.put("depPlaceNm", r.getDepPlaceNm());
            m.put("arrPlaceNm", r.getArrPlaceNm());
            m.put("depPlandTime", r.getDepPlandTime());
            m.put("arrPlandTime", r.getArrPlandTime());
            m.put("charge", r.getCharge());
            m.put("gradeNm", r.getGradeNm());
            m.put("duration", r.getDuration());
            return m;
        }).collect(Collectors.toList());

        UpsertResult result = busService.upsertAllFromApi(rows);
        return ResponseEntity.ok(result);
    }


    // GET
    @GetMapping
    public List<Bus> index() {
        return busService.index();
    }

    @GetMapping("/{id}")
    public Bus show(@PathVariable Long id){
        return busService.show(id);
    }

    // POST
    @PostMapping
    public ResponseEntity<Bus> create(@RequestBody BusForm dto){
        Bus created = busService.create(dto);
        return (created != null) ?
                ResponseEntity.status(HttpStatus.OK).body(created) :
                ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
    }

    // GET /api/buses/search?dep=서울고속&arr=오창&date=2025-07-11
    @GetMapping("/search")
    public ResponseEntity<?> search(
            @RequestParam String dep,
            @RequestParam String arr,
            @RequestParam(required = false) String date // yyyy-MM-dd, 없으면 오늘
    ) {
        try {
            List<Bus> list = busService.search(dep, arr, date);
            return ResponseEntity.ok(list);
        } catch (IllegalArgumentException e) {
            Map<String, String> err = new HashMap<>();
            err.put("Error", e.getMessage());
            err.put("Hint", "필수 : dep, arr / 선택 : date=yyyy-MM-dd");
            return ResponseEntity.badRequest().body(err);
        }
    }

    // GET /api/buses/terminals : 터미널 목록 조회
    @GetMapping("/terminals")
    public ResponseEntity<?> terminals() {
        try{
            List<Map<String, String>> list = busApiService.fetchTerminals();
            return ResponseEntity.ok(list);
        } catch (Exception e) {
            Map<String, String> err = new HashMap<>();
            err.put("Error", "터미널 목록 조회 실패");
            err.put("Detail", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(err);
        }
    }

    // GET /api/buses/sync?depTerm=..
    @GetMapping("/sync")
    public ResponseEntity<?> sync(
            @RequestParam(required = false) String routeId,
            @RequestParam(name = "depTerm", required = false) String depTerminalId,
            @RequestParam(name = "arrTerm", required = false) String arrTerminalId,
            @RequestParam(required = false) String date // yyyy-mm--dd
    ) {
        try {
            LocalDate day = (date == null || date.isBlank())
                    ? LocalDate.now()
                    : LocalDate.parse(date); // yyyy-MM-dd

            // 공공 API -> 업서트용 행으로 변환
            List<Map<String, String>> rows =
                    busApiService.fetchForUpsert(routeId, depTerminalId, arrTerminalId, day);

        UpsertResult result = busService.upsertAllFromApi(rows);
        return ResponseEntity.ok(result);
        } catch (Exception e) {
            Map<String, String> err = new HashMap<>();
            err.put("Error", "동기화 실패");
            err.put("Detail", e.getMessage());
            err.put("Hint", "routeId 또는 depTerm/arrTerm(+date=yyyy-MM-dd)로 호출");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(err);
        }
    }




}


