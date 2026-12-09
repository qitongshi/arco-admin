/**
 * 登录 / 登出接口（Spring Security 认证入口）。
 *
 * <p>控制器只把 HTTP 请求交给 AuthenticationManager，并从领域登录结果组装响应；
 * 不查库、不比对密码、不生成权限数据。响应不含 permKeys / passwordHash / 角色列表。</p>
 */
package com.ontology.admin.runtime.interfaces;

import com.ontology.admin.auth.interfaces.ApiException;
import com.ontology.admin.auth.interfaces.AuthApi;
import com.ontology.admin.auth.interfaces.AuthDtos;
import com.ontology.admin.runtime.query.DemoQueryRepository;
import com.ontology.admin.runtime.query.OntologyDtos;
import com.ontology.admin.runtime.security.AuthViews;
import com.ontology.admin.runtime.security.DomainAuthenticationToken;
import com.ontology.admin.runtime.security.LoginPrincipal;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.Objects;

@RestController
@RequestMapping("/api/v1/auth")
@CrossOrigin(origins = {
        "http://localhost:3000", "http://127.0.0.1:3000",
        "https://ace87d23c96ecb580.app.workbuddy.host"
})
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final AuthApi authApi;
    private final DemoQueryRepository query;

    public AuthController(AuthenticationManager authenticationManager,
                          AuthApi authApi,
                          DemoQueryRepository query) {
        this.authenticationManager = Objects.requireNonNull(authenticationManager);
        this.authApi = Objects.requireNonNull(authApi);
        this.query = Objects.requireNonNull(query);
    }

    /** POST /api/v1/auth/login —— 登录；失败统一 A2，不区分账号不存在与口令错误 */
    @PostMapping("/login")
    public ResponseEntity<Object> login(@RequestBody Map<String, String> body) {
        String account = body.get("account") == null ? "" : body.get("account").trim();
        String rawPassword = body.get("rawPassword") == null ? "" : body.get("rawPassword");
        if (account.isEmpty() || rawPassword.isEmpty()) {
            return domainError(401, "A2", "请输入账号与密码");
        }

        try {
            Authentication auth = authenticationManager.authenticate(
                    new DomainAuthenticationToken(account, rawPassword));
            LoginPrincipal p = (LoginPrincipal) auth.getPrincipal();

            OntologyDtos.User profile = query.users(null, null).stream()
                    .filter(u -> p.userId().equals(u.userId()))
                    .findFirst().orElse(null);

            return ResponseEntity.ok(Map.of(
                    "token", p.token(),
                    "sessionId", p.sessionId(),
                    "activeDuty", p.activeDuty() == null ? "" : p.activeDuty(),
                    "availableDuties", p.availableDuties(),
                    "username", profile == null ? p.account() : profile.username(),
                    "nickname", profile == null ? p.account() : profile.nickname()));
        } catch (AuthenticationException e) {
            return domainError(401, "A2", "凭证无效或账号不存在");
        }
    }

    /** POST /api/v1/auth/logout —— 使服务端会话失效；前端随后清除本地令牌 */
    @PostMapping("/logout")
    public ResponseEntity<Object> logout() {
        LoginPrincipal p = AuthViews.currentPrincipal();
        if (p == null) return domainError(401, "A2", "登录状态已失效，请重新登录");
        try {
            AuthDtos.CommandResponse result = authApi.logout(p.sessionId());
            return ResponseEntity.ok(Map.of("ok", result.ok()));
        } catch (ApiException e) {
            return domainError(e.error().status(), e.error().axiom(), e.error().message());
        }
    }

    private static ResponseEntity<Object> domainError(int status, String axiom, String message) {
        return ResponseEntity.status(status)
                .body(Map.of("status", status, "axiom", axiom, "message", message));
    }
}
