/**
 * 认证适配的只读投影工具。
 *
 * <p>只做三件事：从薄 token 解析会话标识、读取当前安全主体、把服务端会话态投影为
 * 前端会话视图。权限与履职身份的唯一权威仍是领域 SessionState，本类不参与判定。</p>
 */
package com.ontology.admin.runtime.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ontology.admin.auth.domain.model.session.SessionState;
import com.ontology.admin.auth.domain.model.shared.PermKey;
import com.ontology.admin.auth.infrastructure.session.InMemoryTokenIssuer;
import com.ontology.admin.runtime.query.OntologyDtos;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.IOException;
import java.util.List;
import java.util.Map;

public final class AuthViews {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private AuthViews() {}

    /** 从领域薄 token 中读取指定 claim（只含 sid / iid / uid） */
    public static String claim(String token, String key) {
        String decoded = InMemoryTokenIssuer.decode(token);
        for (String part : decoded.split(";")) {
            String[] kv = part.split("=", 2);
            if (kv.length == 2 && kv[0].equals(key)) return kv[1];
        }
        return null;
    }

    public static LoginPrincipal currentPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof LoginPrincipal p)) return null;
        return p;
    }

    /** 服务端会话态 → 前端会话视图；permKeys 只来自 SessionState，不从 token 解析 */
    public static OntologyDtos.SessionView sessionView(
            SessionState session, String username, String nickname, boolean threeAdminsEnabled) {
        List<String> keys = session.permKeys().stream()
                .map(PermKey::value)
                .sorted()
                .toList();
        String duty = session.activeDuty() == null ? null : session.activeDuty().duty().name();
        return new OntologyDtos.SessionView(
                session.identityId().value(),
                session.userId().value(),
                username,
                nickname,
                duty,
                keys,
                (int) session.permVersion(),
                threeAdminsEnabled);
    }

    public static String userField(ObjectNode root, String userId, String field, String fallback) {
        JsonNode users = root == null ? null : root.get("users");
        if (users != null && users.isArray()) {
            for (JsonNode u : users) {
                if (userId.equals(u.path("userId").asText())) {
                    JsonNode value = u.get(field);
                    if (value != null && !value.isNull() && !value.asText().isBlank()) {
                        return value.asText();
                    }
                }
            }
        }
        return fallback;
    }

    /** 与前端 ApiError 同构的错误体，供安全过滤器与控制器复用 */
    public static void writeJson(HttpServletResponse response, int status,
                                 String axiom, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        MAPPER.writeValue(response.getWriter(),
                Map.of("status", status, "axiom", axiom, "message", message));
    }
}
