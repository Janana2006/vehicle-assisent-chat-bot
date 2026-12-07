package com.ai.boat.service.engine;

import java.util.Map;

/**
 * Turns Sinhala script into "Singlish" (Sinhala typed with English letters), e.g.
 * "Password \u0D91\u0D9A \u0DC0\u0DD9\u0DB1\u0DC3\u0DCA \u0D9A\u0DBB\u0DB1\u0DCA\u0DB1\u0DDA \u0D9A\u0DDC\u0DC4\u0DDC\u0DB8\u0DAF?" -> "Password eka wenas karanne kohomada?".
 * FaqEngine uses it so every Sinhala question in the knowledge files can also be found when
 * the user types it in Singlish (with typos). Pure helper, no Spring.
 */
public final class SinhalaRomanizer {
    private SinhalaRomanizer() {}

    private static final Map<Character, String> CONSONANT = Map.ofEntries(
            Map.entry('\u0D9A', "k"),
            Map.entry('\u0D9B', "kh"),
            Map.entry('\u0D9C', "g"),
            Map.entry('\u0D9D', "gh"),
            Map.entry('\u0D9E', "ng"),
            Map.entry('\u0D9F', "ng"),
            Map.entry('\u0DA0', "ch"),
            Map.entry('\u0DA1', "chh"),
            Map.entry('\u0DA2', "j"),
            Map.entry('\u0DA3', "jh"),
            Map.entry('\u0DA4', "ny"),
            Map.entry('\u0DA5', "gn"),
            Map.entry('\u0DA7', "t"),
            Map.entry('\u0DA8', "th"),
            Map.entry('\u0DA9', "d"),
            Map.entry('\u0DAA', "dh"),
            Map.entry('\u0DAB', "n"),
            Map.entry('\u0DAC', "nd"),
            Map.entry('\u0DAD', "th"),
            Map.entry('\u0DAE', "th"),
            Map.entry('\u0DAF', "d"),
            Map.entry('\u0DB0', "dh"),
            Map.entry('\u0DB1', "n"),
            Map.entry('\u0DB3', "nd"),
            Map.entry('\u0DB4', "p"),
            Map.entry('\u0DB5', "ph"),
            Map.entry('\u0DB6', "b"),
            Map.entry('\u0DB7', "bh"),
            Map.entry('\u0DB8', "m"),
            Map.entry('\u0DB9', "mb"),
            Map.entry('\u0DBA', "y"),
            Map.entry('\u0DBB', "r"),
            Map.entry('\u0DBD', "l"),
            Map.entry('\u0DC0', "w"),
            Map.entry('\u0DC1', "sh"),
            Map.entry('\u0DC2', "sh"),
            Map.entry('\u0DC3', "s"),
            Map.entry('\u0DC4', "h"),
            Map.entry('\u0DC5', "l"),
            Map.entry('\u0DC6', "f"));

    private static final Map<Character, String> VOWEL = Map.ofEntries(
            Map.entry('\u0D85', "a"),
            Map.entry('\u0D86', "a"),
            Map.entry('\u0D87', "ae"),
            Map.entry('\u0D88', "ae"),
            Map.entry('\u0D89', "i"),
            Map.entry('\u0D8A', "i"),
            Map.entry('\u0D8B', "u"),
            Map.entry('\u0D8C', "u"),
            Map.entry('\u0D8D', "ru"),
            Map.entry('\u0D91', "e"),
            Map.entry('\u0D92', "e"),
            Map.entry('\u0D93', "ai"),
            Map.entry('\u0D94', "o"),
            Map.entry('\u0D95', "o"),
            Map.entry('\u0D96', "au"));

    private static final Map<Character, String> SIGN = Map.ofEntries(
            Map.entry('\u0DCF', "a"),
            Map.entry('\u0DD0', "ae"),
            Map.entry('\u0DD1', "ae"),
            Map.entry('\u0DD2', "i"),
            Map.entry('\u0DD3', "i"),
            Map.entry('\u0DD4', "u"),
            Map.entry('\u0DD6', "u"),
            Map.entry('\u0DD8', "ru"),
            Map.entry('\u0DD9', "e"),
            Map.entry('\u0DDA', "e"),
            Map.entry('\u0DDB', "ai"),
            Map.entry('\u0DDC', "o"),
            Map.entry('\u0DDD', "o"),
            Map.entry('\u0DDE', "au"));

    /** True when the text contains at least one Sinhala letter. */
    public static boolean hasSinhala(String text) {
        if (text == null) return false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 0x0D80 && c <= 0x0DFF) return true;
        }
        return false;
    }

    /** Sinhala letters -> English letters; everything that is not Sinhala is copied as it is. */
    public static String toSinglish(String t) {
        if (t == null) return null;
        StringBuilder out = new StringBuilder();
        int n = t.length();
        int i = 0;
        while (i < n) {
            char c = t.charAt(i);
            String base = CONSONANT.get(c);
            if (base != null) {
                i++;
                if (i < n && t.charAt(i) == '\u200D') i++;                    // joiner (conjuncts)
                if (i < n && t.charAt(i) == '\u0DCA') {                       // hal kirima: no vowel
                    out.append(base);
                    i++;
                    if (i < n && t.charAt(i) == '\u200D') i++;
                } else if (i < n && SIGN.containsKey(t.charAt(i))) {
                    out.append(base).append(SIGN.get(t.charAt(i)));
                    i++;
                } else {
                    out.append(base).append('a');
                }
            } else if (VOWEL.containsKey(c)) {
                out.append(VOWEL.get(c));
                i++;
            } else if (c == '\u0D82') { out.append("ng"); i++;
            } else if (c == '\u0D83') { out.append('h'); i++;
            } else if (c == '\u200D' || c == '\u200C') { i++;
            } else { out.append(c); i++; }
        }
        return out.toString();
    }
}