package com.anchoros.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 轻量纯 JDK HS256 JWT 签发与校验服务（零额外三方依赖）。
 */
@Service
public class JwtTokenService {

    private static final String HEADER_JSON = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
    private final ObjectMapper objectMapper;
    private final byte[] secretBytes;
    private final long ttlSeconds;

    public JwtTokenService(
            ObjectMapper objectMapper,
            @Value("${anchoros.auth.jwt-secret:anchoros-local-dev-jwt-secret-change-in-prod-2026}") String secret,
            @Value("${anchoros.auth.token-ttl-hours:168}") long ttlHours
    ) {
        this.objectMapper = objectMapper;
        this.secretBytes = (secret == null || secret.isBlank()
                ? "anchoros-local-dev-jwt-secret-change-in-prod-2026"
                : secret).getBytes(StandardCharsets.UTF_8);
        this.ttlSeconds = Math.max(1L, ttlHours) * 3600L;
    }

    public record TokenClaims(Long userId, String username, String role, long expiresAt) {}

    public String issueToken(UserAccount user) {
        try {
            long now = Instant.now().getEpochSecond();
            long exp = now + ttlSeconds;
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("sub", user.getId());
            payload.put("username", user.getUsername());
            payload.put("role", user.getRole());
            payload.put("iat", now);
            payload.put("exp", exp);

            String headerB64 = b64Url(HEADER_JSON.getBytes(StandardCharsets.UTF_8));
            String payloadB64 = b64Url(objectMapper.writeValueAsBytes(payload));
            String signingInput = headerB64 + "." + payloadB64;
            String sigB64 = b64Url(hmacSha256(signingInput));
            return signingInput + "." + sigB64;
        } catch (Exception e) {
            throw new IllegalStateException("签发 JWT 失败", e);
        }
    }

    public TokenClaims verify(String token) {
        if (token == null || token.isBlank()) return null;
        String[] parts = token.split("\\.");
        if (parts.length != 3) return null;
        try {
            String signingInput = parts[0] + "." + parts[1];
            byte[] expectedSig = hmacSha256(signingInput);
            byte[] actualSig = Base64.getUrlDecoder().decode(parts[2]);
            if (!MessageDigest.isEqual(expectedSig, actualSig)) {
                return null;
            }
            byte[] payloadBytes = Base64.getUrlDecoder().decode(parts[1]);
            JsonNode node = objectMapper.readTree(payloadBytes);
            long exp = node.path("exp").asLong(0L);
            if (exp <= Instant.now().getEpochSecond()) {
                return null;
            }
            long userId = node.path("sub").asLong(0L);
            String username = node.path("username").asText("");
            String role = node.path("role").asText("USER");
            if (userId <= 0 || username.isBlank()) {
                return null;
            }
            return new TokenClaims(userId, username, role, exp);
        } catch (Exception e) {
            return null;
        }
    }

    private byte[] hmacSha256(String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secretBytes, "HmacSHA256"));
        return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
    }

    private static String b64Url(byte[] raw) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
    }
}
