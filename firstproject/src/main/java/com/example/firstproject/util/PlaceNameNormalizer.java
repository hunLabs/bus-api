package com.example.firstproject.util;

import java.util.regex.Pattern;

public class PlaceNameNormalizer {

    private PlaceNameNormalizer() {}

    private static final Pattern MULTI_SPACE = Pattern.compile("\\s+");
    private static final Pattern PARENS_BLOCK = Pattern.compile("\\s*\\([^)]*\\)");

    public static String normalize(String raw) {
        if (raw == null) return "";

        String s = raw.trim(); // 1. 앞뒤 공백 제거
        s = toHalfWidth(s); // 2. 전각 -> 반각 변환
        s = unifySpecials(s); // 3. 특수 문자 통일
        s = PARENS_BLOCK.matcher(s).replaceAll(""); // 괄호 안 제거
        s = MULTI_SPACE.matcher(s).replaceAll(" "); // 여러 공백 1칸
        s = s.trim(); // 마무리 공백 제거

        return s;
    }

    // 전각 -> 반각 변환
    private static String toHalfWidth(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (char ch : s.toCharArray()) {
            if (ch == 0x3000) { // 전각 공백
                sb.append(' ');
            } else if (ch >= 0xFF01 && ch <= 0xFF5E) {
                sb.append((char) (ch - 0xFEE0)); // 전각 기본 기호
            } else {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    // 특수 문자 통일
    private static String unifySpecials(String s) {
        s = s.replace('–', '-').replace('—', '-').replace('−', '-');
        s = s.replace('·', ' ')
                .replace('•', ' ')
                .replace('∙', ' ')
                .replace('・', ' ')
                .replace('ㆍ', ' ');
        return s;
    }

}
