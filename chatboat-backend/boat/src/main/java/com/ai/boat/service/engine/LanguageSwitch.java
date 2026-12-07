package com.ai.boat.service.engine;

import com.ai.boat.util.Lang;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Understands "give that in Sinhala" in the many ways people type it: "oke sinhalem denna", "sinhalen kiyanna",
 * "tmail walin denna", "english wlin kiyanna", "say that in tamil", "translate to sinhala", "සිංහලෙන් කියන්න" ...
 * It needs BOTH a language name (typos allowed) AND a "give / say / translate" word, and exactly one language.
 * A plain question like "sinhala puluwmd" (can you speak Sinhala?) is NOT a switch - that is answered by the ability reply.
 *
 * To teach it a new way of asking, add the word to GIVE below.
 */
public final class LanguageSwitch {
    private LanguageSwitch() {}

    private static final int MAX_LENGTH = 70;

    private static final Pattern ASK_SI = Pattern.compile(
            "(?<![a-z])(si+n+g?h?a+l+\\w*|sinhla\\w*)|සිංහල", Pattern.CASE_INSENSITIVE);
    private static final Pattern ASK_TA = Pattern.compile(
            "(?<![a-z])(t+h?a+m+[ai]*l+\\w*|tmail\\w*|tamizh\\w*|thamizh\\w*)|தமிழ", Pattern.CASE_INSENSITIVE);
    private static final Pattern ASK_EN = Pattern.compile(
            "(?<![a-z])([ei]ng?l[a-z]{0,4}|ingri\\w*|ingreesi\\w*)(?![a-z])|ඉංග්‍රීසි|ஆங்கில", Pattern.CASE_INSENSITIVE);

    /** "give / tell / say / translate" in Singlish, Tanglish, English, Sinhala and Tamil. */
    private static final Pattern GIVE = Pattern.compile(
            "(?<![a-z])(den+\\w*|dnn\\w*|dena|kiy\\w*|kiw\\w*|walin|wlin|walen|welin|walata|translate|reply|answer|respond"
                    + "|say|tell|give|sollunga|sollu|tharunga|kudunga)(?![a-z])"
                    + "|දෙන්න|කියන්න|කියපන්|වලින්|සඳහා|சொல்லுங்கள்|சொல்லு|தாருங்கள்|கொடுங்கள்",
            Pattern.CASE_INSENSITIVE);

    /** The language (Lang.EN / SI / TA) the person wants the answer in, or empty if this is not such a request. */
    public static Optional<String> requested(String message) {
        if (message == null || message.isBlank() || message.length() > MAX_LENGTH) return Optional.empty();
        List<String> asked = new ArrayList<>();
        if (ASK_SI.matcher(message).find()) asked.add(Lang.SI);
        if (ASK_TA.matcher(message).find()) asked.add(Lang.TA);
        if (ASK_EN.matcher(message).find()) asked.add(Lang.EN);
        if (asked.size() != 1 || !GIVE.matcher(message).find()) return Optional.empty();
        return Optional.of(asked.get(0));
    }
}