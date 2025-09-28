package com.example.firstproject.web;

import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

public final class OwnerContextHolder {

    private OwnerContextHolder() {}
    private static final String KEY = "OWNER_CONTEXT";

    public static void set(OwnerContext ctx) {
        RequestContextHolder.currentRequestAttributes()
                .setAttribute(KEY, ctx, RequestAttributes.SCOPE_REQUEST);
    }

    public static OwnerContext getOrNull() {
        var attrs = RequestContextHolder.getRequestAttributes();
        if (attrs == null) return null;
        return (OwnerContext) attrs.getAttribute(KEY, RequestAttributes.SCOPE_REQUEST);
    }

    public static OwnerContext getOrThrow() {
        OwnerContext ctx = getOrNull();
        if (ctx == null) throw new IllegalStateException("OwnerContext not set");
        return ctx;
    }

    public static void clear() {
        var attrs = RequestContextHolder.getRequestAttributes();
        if (attrs != null) {
            attrs.removeAttribute(KEY, RequestAttributes.SCOPE_REQUEST);
        }
    }

    // 컨트롤러/서비스에서 사용하는 표준 진입점
    public static OwnerContext currentOwner() {
        return getOrThrow();
    }

    // 현재 오너 키 문자열 반환
    public static String currentOwnerKey() {
        Object oc = getOrThrow();
        // 메서드 우선 시도
        for (String m : new String[]{"getOwnerKey", "getKey", "key"}) {
            try {
                var method = oc.getClass().getMethod(m);
                Object v = method.invoke(oc);
                if (v != null) return String.valueOf(v);
            } catch (Throwable ignore) {}
        }
        // 필드 시도
        for (String f : new String[]{"ownerKey", "key"}) {
            try {
                var field = oc.getClass().getDeclaredField(f);
                field.setAccessible(true);
                Object v = field.get(oc);
                if (v != null) return String.valueOf(v);
            } catch (Throwable ignore) {}
        }
        throw new IllegalStateException("Cannot resolve ownerKey from OwnerContext");
    }

    // 현재 오너 타입 문자열 반환 (enum이면 name())
    public static String currentOwnerType() {
        Object oc = getOrThrow();
        // 메서드 우선 시도
        for (String m : new String[]{"getOwnerType", "getType", "type"}) {
            try {
                var method = oc.getClass().getMethod(m);
                Object v = method.invoke(oc);
                if (v != null) return (v instanceof Enum<?> e) ? e.name() : String.valueOf(v);
            } catch (Throwable ignore) {}
        }
        // 필드 시도
        for (String f : new String[]{"ownerType", "type"}) {
            try {
                var field = oc.getClass().getDeclaredField(f);
                field.setAccessible(true);
                Object v = field.get(oc);
                if (v != null) return (v instanceof Enum<?> e) ? e.name() : String.valueOf(v);
            } catch (Throwable ignore) {}
        }
        throw new IllegalStateException("Cannot resolve ownerType from OwnerContext");
    }
}
