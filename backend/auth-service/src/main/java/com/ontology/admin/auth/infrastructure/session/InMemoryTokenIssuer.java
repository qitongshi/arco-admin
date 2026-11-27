package com.ontology.admin.auth.infrastructure.session;

import com.ontology.admin.auth.application.ApplicationPorts;
import com.ontology.admin.auth.domain.model.session.SessionState;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 薄 token 签发适配器（Step 3 续：内存实现）。
 *
 * 契约（A2 / A14 / 裁决 3/5）：token 只含 sessionId / identityId / activeTenantId / userId。
 * 严禁塞入 permKeys、activeDuty、角色、passwordHash —— 否则 permVersion 懒失效
 * 与"权限撤销零延迟"立刻失效。Step 4 换 JWT 时同样受此契约约束。
 */
public final class InMemoryTokenIssuer implements ApplicationPorts.TokenIssuer {

    @Override
    public String issue(SessionState session) {
        String claims = "sid=" + session.id().value()
                + ";iid=" + session.identityId().value()
                + ";tid=" + session.activeTenantId().value()
                + ";uid=" + session.userId().value();
        return "owb." + Base64.getUrlEncoder().withoutPadding()
                .encodeToString(claims.getBytes(StandardCharsets.UTF_8));
    }

    /** 供冒烟测试解码核对"薄"契约；Step 4 由网关验签后得到同样四个字段 */
    public static String decode(String token) {
        if (token == null || !token.startsWith("owb.")) {
            throw new IllegalArgumentException("非法 token");
        }
        byte[] raw = Base64.getUrlDecoder().decode(token.substring(4));
        return new String(raw, StandardCharsets.UTF_8);
    }
}
