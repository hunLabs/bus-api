package com.example.firstproject.controller;

import com.example.firstproject.entity.Favorite;
import com.example.firstproject.service.FavoriteService;
import com.example.firstproject.service.TerminalDirectory;
import com.example.firstproject.util.PlaceNameNormalizer;
import com.example.firstproject.web.OwnerContextHolder;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Controller
@RequiredArgsConstructor
public class FavoritePageController {

    private final FavoriteService favoriteService;
    private final TerminalDirectory terminalDirectory;

    @GetMapping("/favorites")
    public String index(@RequestParam(required = false) String sort,
                        @RequestParam(required = false) String q,
                        @RequestParam(defaultValue = "0") int page,
                        @RequestParam(defaultValue = "20") int size,
                        Model model) {

        // OwnerContextHolder 헬퍼 사용
        String ownerKey  = OwnerContextHolder.currentOwnerKey();
        String ownerType = OwnerContextHolder.currentOwnerType();

        Page<Favorite> pageResult = favoriteService.list(ownerKey, ownerType, q, sort, page, size);

        // 데이터 바인딩
        model.addAttribute("items", pageResult.getContent());
        model.addAttribute("page", pageResult);

        // 널/기본값 정리
        String sortSafe = (sort == null ? "recent" : sort);
        String qSafe = (q == null ? "" : q);
        model.addAttribute("sort", sortSafe);
        model.addAttribute("q", qSafe);

        // 뷰 편의 플래그
        model.addAttribute("sort_recent", "recent".equals(sortSafe));
        model.addAttribute("sort_most",   "most-used".equals(sortSafe));
        model.addAttribute("sort_alpha",  "alpha".equals(sortSafe));
        model.addAttribute("pagePrev", Math.max(0, page - 1));
        model.addAttribute("pageNext", page + 1);
        model.addAttribute("pageNum",  page + 1);

        return "favorites/index"; // templates/favorites/index.mustache
    }

    @GetMapping("/bus/favorites")
    public String redirectFromBus() {
        return "redirect:/favorites";
    }

    @GetMapping("/favorites/go")
    public String go(@RequestParam String dep, @RequestParam String arr, @RequestParam(required = false) Long id) {
        String url = "redirect:/favorites/select?dep="
                + URLEncoder.encode(dep, StandardCharsets.UTF_8)
                + "&arr=" + URLEncoder.encode(arr, StandardCharsets.UTF_8);
        if (id != null) url += "&id=" + id;
        return url;
    }

    @GetMapping("/favorites/select")
    public String select(@RequestParam String dep,
                         @RequestParam String arr,
                         @RequestParam(required = false) Long id) {

        if (id != null) {
            var ownerKey = OwnerContextHolder.currentOwnerKey();
            var ownerType = OwnerContextHolder.currentOwnerType();
            favoriteService.touchUsage(id, ownerKey, ownerType);
        }

        String depN = PlaceNameNormalizer.normalize(dep);
        String arrN = PlaceNameNormalizer.normalize(arr);

        String depId = terminalDirectory.findIdByName(depN)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
        String arrId = terminalDirectory.findIdByName(arrN)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));

        return "redirect:/bus/home?prefDepId="
                + URLEncoder.encode(depId, StandardCharsets.UTF_8)
                + "&prefArrId="
                + URLEncoder.encode(arrId, StandardCharsets.UTF_8)
                + (id != null ? "&favId=" + id : "");
    }
}
