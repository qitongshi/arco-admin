package com.ontology.admin.auth.infrastructure.crypto;

import com.ontology.admin.auth.domain.service.Ports;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * 口令哈希适配器（Step 3 续：内存实现）。
 *
 * !!! 生产替换点 !!! Step 4 必须替换为 BCryptPasswordEncoder（自带随机盐 + 慢哈希），
 * 端口 Ports.PasswordHasher 不变，UserIdentity / CredentialVerifier 一行不改。
 * SHA-256 仅用于本阶段可编译、可测试的确定性验证，不建议用于生产口令存储。
 */
public final class InMemoryPasswordHasher implements Ports.PasswordHasher {

    private static final String PREFIX = "sha256$";

    @Override
    public String hash(String raw) {
        if (raw == null) throw new IllegalArgumentException("口令不能为空");
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((PREFIX + raw).getBytes(StandardCharsets.UTF_8));
            return PREFIX + HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }

    @Override
    public boolean matches(String raw, String hash) {
        return raw != null && hash != null && hash.equals(hash(raw));
    }
}
