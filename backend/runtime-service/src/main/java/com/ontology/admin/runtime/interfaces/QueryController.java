/**
 * 只读查询接口（C14 interfaces 层）。
 *
 * <p>错误响应体 {status, axiom, message} 与前端 client.ts 的 ApiError 对齐；
 * 状态码口径复用 common-domain/DomainErrorMapping（C10）：
 * 401=A2/A14，403=A16/A17，409=A11/A13/A20，其余 400（A1/A15/A21 于 V3.0 退役）。</p>
 *
 * <p>本版仅暴露查询（读写分离）；命令侧按 C18/C19 接生产适配器后再开放。</p>
 */
package com.ontology.admin.runtime.interfaces;

import com.ontology.admin.auth.bootstrap.AdapterWiring;
import com.ontology.admin.auth.domain.model.session.SessionId;
import com.ontology.admin.auth.domain.model.session.SessionState;
import com.ontology.admin.auth.domain.model.shared.AdminDutyType;
import com.ontology.admin.auth.interfaces.ApiException;
import com.ontology.admin.auth.interfaces.AuthApi;
import com.ontology.admin.auth.interfaces.AuthDtos;
import com.ontology.admin.runtime.query.DemoQueryRepository;
import com.ontology.admin.runtime.query.OntologyDtos;
import com.ontology.admin.runtime.security.AuthViews;
import com.ontology.admin.runtime.security.LoginPrincipal;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@CrossOrigin(origins = {
        "http://localhost:3000", "http://127.0.0.1:3000",
        "https://ace87d23c96ecb580.app.workbuddy.host"
})
public class QueryController {

    private final DemoQueryRepository query;
    private final AdapterWiring authWiring;
    private final AuthApi authApi;

    public QueryController(DemoQueryRepository query, AdapterWiring authWiring, AuthApi authApi) {
        this.query = query;
        this.authWiring = authWiring;
        this.authApi = authApi;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of("status", "UP", "ontology", "V3.3", "mode", "demo");
    }

    // --- 字典上下文（A9：受控枚举唯一下拉来源） ---
    @GetMapping("/dict/types")
    public List<OntologyDtos.DictionaryType> dictTypes() {
        return query.dictionaryTypes();
    }

    @GetMapping("/dict/items")
    public List<OntologyDtos.DictionaryItem> dictItems(@RequestParam("code") String code) {
        return query.dictionaryItemsByCode(code);
    }

    @GetMapping("/dict/items/all")
    public List<OntologyDtos.DictionaryItem> dictItemsAll() {
        return query.dictionaryItemsAll();
    }

    @GetMapping("/dict/items/by-type")
    public List<OntologyDtos.DictionaryItem> dictItemsByType(@RequestParam("typeId") String typeId) {
        return query.dictionaryItemsByTypeId(typeId);
    }

    // --- 会话 / 权限（A2/A14：服务端会话态投影，不从 token 解析） ---
    @GetMapping("/session/current")
    public ResponseEntity<Object> session() {
        LoginPrincipal principal = AuthViews.currentPrincipal();
        if (principal == null) return domainError(401, "A2", "登录状态已失效，请重新登录");
        SessionState session = authWiring.sessionRepo
                .findById(new SessionId(principal.sessionId())).orElse(null);
        if (session == null) return domainError(401, "A14", "会话不存在或已失效");
        return ResponseEntity.ok(sessionView(session, principal));
    }

    @PostMapping("/session/switch")
    public ResponseEntity<Object> switchDuty(@RequestParam("duty") String duty) {
        LoginPrincipal principal = AuthViews.currentPrincipal();
        if (principal == null) return domainError(401, "A2", "登录状态已失效，请重新登录");
        if (!authWiring.threeAdminsEnabled()) {
            return domainError(409, "A16", "三员管理未启用，无法切换履职身份");
        }

        AdminDutyType target;
        try {
            target = AdminDutyType.valueOf(duty);
        } catch (IllegalArgumentException e) {
            return domainError(400, "A16", "未知履职身份，无法切换");
        }

        try {
            authApi.switchDuty(new AuthDtos.SwitchDutyRequest(principal.sessionId(), target));
        } catch (ApiException e) {
            return domainError(e.error().status(), e.error().axiom(), e.error().message());
        }

        SessionState session = authWiring.sessionRepo
                .findById(new SessionId(principal.sessionId())).orElse(null);
        if (session == null) return domainError(401, "A14", "会话不存在或已失效");
        return ResponseEntity.ok(sessionView(session, principal));
    }

    /** 领域会话态 + 演示用户资料 → 前端会话视图 */
    private OntologyDtos.SessionView sessionView(SessionState session, LoginPrincipal principal) {
        String username = principal.account() == null ? "" : principal.account();
        String nickname = username;
        for (OntologyDtos.User u : query.users(null, null)) {
            if (u.userId().equals(session.userId().value())) {
                username = u.username();
                nickname = u.nickname();
                break;
            }
        }
        return AuthViews.sessionView(session, username, nickname, authWiring.threeAdminsEnabled());
    }

    // --- 各上下文只读投影 ---
    @GetMapping("/users")
    public List<OntologyDtos.User> users(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status) {
        return query.users(keyword, status);
    }

    @GetMapping("/identities")
    public List<OntologyDtos.UserIdentity> identities() { return query.identities(); }

    @GetMapping("/organizations")
    public List<OntologyDtos.Organization> organizations() { return query.organizations(); }

    @GetMapping("/roles")
    public List<OntologyDtos.Role> roles() { return query.roles(); }

    @GetMapping("/permissions")
    public List<OntologyDtos.Permission> permissions() { return query.permissions(); }

    @GetMapping("/menus")
    public List<OntologyDtos.Menu> menus() { return query.menus(); }

    @GetMapping("/files")
    public List<OntologyDtos.FileResource> files() { return query.files(); }

    @GetMapping("/configs")
    public List<OntologyDtos.SystemConfig> configs() { return query.systemConfigs(); }

    @GetMapping("/login-logs")
    public List<OntologyDtos.LoginLog> loginLogs() { return query.loginLogs(); }

    /** 审计日志读鉴权：CFG-01 开启按 A17 独占，关闭按 A3 权限键 */
    @GetMapping("/operation-logs")
    public ResponseEntity<Object> operationLogs() {
        LoginPrincipal principal = AuthViews.currentPrincipal();
        if (principal == null) return domainError(401, "A2", "登录状态已失效，请重新登录");
        SessionState session = authWiring.sessionRepo
                .findById(new SessionId(principal.sessionId())).orElse(null);
        if (session == null) return domainError(401, "A14", "会话不存在或已失效");

        if (authWiring.threeAdminsEnabled()) {
            if (!"AUDIT_ADMIN".equals(principal.activeDuty())) {
                return domainError(403, "A17",
                        "A17 审计独占：完整明细读权限仅 AUDIT_ADMIN（C10 映射 403）");
            }
            return ResponseEntity.ok(query.operationLogs(principal.activeDuty()));
        }

        boolean canRead = session.permKeys().stream()
                .anyMatch(k -> "audit:log:list".equals(k.value()));
        if (!canRead) {
            return domainError(403, "A3", "当前身份没有审计日志读权限");
        }
        return ResponseEntity.ok(query.operationLogsUnrestricted());
    }

    private ResponseEntity<Object> domainError(int status, String axiom, String message) {
        return ResponseEntity.status(status)
                .body(Map.of("status", status, "axiom", axiom, "message", message));
    }
}
