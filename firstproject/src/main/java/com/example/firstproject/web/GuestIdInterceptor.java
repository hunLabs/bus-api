package com.example.firstproject.web;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;
import java.util.UUID;

@Component
public class GuestIdInterceptor implements HandlerInterceptor {

    public static final String COOKIE_NAME = "guestId";

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
        // 1. 쿠키에서 guestId 찾기
        String guestId = null;
        Cookie[] cookies = req.getCookies();
        if (cookies != null) {
            guestId = Arrays.stream(cookies)
                    .filter(c -> COOKIE_NAME.equals(c.getName()))
                    .map(Cookie::getValue)
                    .findFirst().orElse(null);
        }

        // 2. 없거나 이상하면 새로 발급
        if (guestId == null || guestId.length() > 64) {
            guestId = UUID.randomUUID().toString();

            // Set-Cookie 헤더로 내려보내기
            ResponseCookie setCookie = ResponseCookie.from(COOKIE_NAME, guestId)
                    .httpOnly(true)
                    .secure(false)
                    .sameSite("Lax")
                    .path("/")
                    .maxAge(365 * 24 * 60 * 60) // 365일
                    .build();
            res.addHeader("Set-Cookie", setCookie.toString());
        }

        // 3. 정보 보관
        OwnerContextHolder.set(new OwnerContext(OwnerType.GUEST, guestId));
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest req, HttpServletResponse res, Object handler, Exception ex) {
        // 요청 끝나면 삭제
        OwnerContextHolder.clear();
    }
}
