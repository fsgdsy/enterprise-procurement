package com.enterprise.procurement.request.infrastructure.auth;

import com.enterprise.procurement.request.application.identity.CredentialService;
import com.enterprise.procurement.request.application.identity.UnauthenticatedException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * 基于 HMAC-SHA256 签名的 JWT 实现。令牌载荷只包含 userId、签发时间和过期时间，
 * 角色与部门由服务端按 userId 查询用户资料获得。
 */
@Component
public class JwtCredentialService implements CredentialService {
    private static final Logger log = LoggerFactory.getLogger(JwtCredentialService.class);
    private static final String HEADER_ALGORITHM = "HS256";
    private static final String MAC_ALGORITHM = "HmacSHA256";
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();
    private static final int MIN_KEY_BYTES = 32;
    private static final int MAX_TOKEN_LENGTH = 4096;

    private final JsonMapper json;
    private final byte[] key;
    private final long expirationSeconds;

    public JwtCredentialService(JsonMapper json,
                                @Value("${security.jwt.secret:}") String secret,
                                @Value("${security.jwt.expiration-seconds:1800}") long expirationSeconds) {
        if (expirationSeconds <= 0) {
            throw new IllegalStateException("security.jwt.expiration-seconds 必须大于 0");
        }
        this.json = json;
        this.key = resolveKey(secret);
        this.expirationSeconds = expirationSeconds;
    }

    private static byte[] resolveKey(String secret) {
        if (secret == null || secret.isBlank()) {
            byte[] generated = new byte[MIN_KEY_BYTES];
            new SecureRandom().nextBytes(generated);
            log.warn("未配置 JWT_SECRET，已生成临时随机密钥，重启后已签发凭证全部失效；部署环境必须通过环境变量提供");
            return generated;
        }
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_KEY_BYTES) {
            throw new IllegalStateException("JWT 签名密钥长度至少需要 32 字节");
        }
        return bytes;
    }

    @Override
    public String issue(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("用户 ID 不能为空");
        }
        long now = Instant.now().getEpochSecond();
        String encodedHeader = encode(json.writeValueAsBytes(new TokenHeader(HEADER_ALGORITHM, "JWT")));
        String encodedPayload = encode(json.writeValueAsBytes(
            new TokenPayload(String.valueOf(userId), now, now + expirationSeconds)));
        String signingInput = encodedHeader + "." + encodedPayload;
        return signingInput + "." + encode(sign(signingInput));
    }

    @Override
    public Long verify(String token) {
        if (token == null || token.isBlank() || token.length() > MAX_TOKEN_LENGTH) {
            throw invalid();
        }
        try {
            String[] parts = token.split("\\.", -1);
            if (parts.length != 3 || parts[0].isEmpty() || parts[1].isEmpty() || parts[2].isEmpty()) {
                throw invalid();
            }
            TokenHeader header = json.readValue(DECODER.decode(parts[0]), TokenHeader.class);
            if (!HEADER_ALGORITHM.equals(header.alg())) {
                throw invalid();
            }
            byte[] expectedSignature = sign(parts[0] + "." + parts[1]);
            byte[] providedSignature = DECODER.decode(parts[2]);
            if (!MessageDigest.isEqual(expectedSignature, providedSignature)) {
                throw invalid();
            }
            TokenPayload payload = json.readValue(DECODER.decode(parts[1]), TokenPayload.class);
            if (payload.exp() <= Instant.now().getEpochSecond()) {
                throw invalid();
            }
            if (payload.sub() == null || payload.sub().isBlank()) {
                throw invalid();
            }
            return Long.parseLong(payload.sub());
        } catch (UnauthenticatedException exception) {
            throw exception;
        } catch (Exception exception) {
            throw invalid();
        }
    }

    private byte[] sign(String input) {
        try {
            Mac mac = Mac.getInstance(MAC_ALGORITHM);
            mac.init(new SecretKeySpec(key, MAC_ALGORITHM));
            return mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
        } catch (Exception exception) {
            throw new IllegalStateException("JWT 签名失败", exception);
        }
    }

    private static String encode(byte[] bytes) {
        return ENCODER.encodeToString(bytes);
    }

    private static UnauthenticatedException invalid() {
        return new UnauthenticatedException("登录凭证无效或已过期");
    }

    private record TokenHeader(String alg, String typ) {
    }

    private record TokenPayload(String sub, long iat, long exp) {
    }
}
