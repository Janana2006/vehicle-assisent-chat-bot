package com.ai.boat.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;

/** Small signed login token (HMAC-SHA256): base64(userId.expiry).signature */
@Component
public class TokenService {
    private final byte[] secret;
    private final long ttlSeconds;

    public TokenService(@Value("${app.security.secret:change-this-secret-in-production-please}") String secret,
                        @Value("${app.security.token-hours:72}") long hours) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.ttlSeconds = hours * 3600;
    }

    public String issue(Long userId) {
        String payload = userId + "." + (Instant.now().getEpochSecond() + ttlSeconds);
        return b64(payload.getBytes(StandardCharsets.UTF_8)) + "." + b64(sign(payload));
    }

    /** Returns the user id, or null when the token is missing, forged or expired. */
    public Long verify(String token) {
        try {
            String[] parts = token.split("\\.");
            String payload = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8);
            if (!MessageDigest.isEqual(Base64.getUrlDecoder().decode(parts[1]), sign(payload))) return null;
            String[] p = payload.split("\\.");
            if (Long.parseLong(p[1]) < Instant.now().getEpochSecond()) return null;
            return Long.parseLong(p[0]);
        } catch (Exception e) {
            return null;
        }
    }

    private byte[] sign(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String b64(byte[] b) { return Base64.getUrlEncoder().withoutPadding().encodeToString(b); }
}
