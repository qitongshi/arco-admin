/**
 * 只读查询接口（C14 interfaces 层）。
 *
 * <p>错误响应体 {status, axiom, message} 与前端 client.ts 的 ApiError 对齐；
 * 状态码口径复用 common-domain/DomainErrorMapping（C10）：
 * 401=A2/A14，403=A1/A15/A16/A17，409=A11/A13/A20/A21，其余 400。</p>
 *
 * <p>本版仅暴露查询（读写分离）；命令侧按 C18/C19 接生产适配器后再开放。</p>
 */
package com.ontology.admin.runtime.interfaces;

import com.ontology.admin.runtime.query.DemoQueryRepository;
import com.ontology.admin.runtime.query.OntologyDtos;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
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

    public QueryController(DemoQueryRepository query) {
        this.query = query;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of("status", "UP", "ontology", "V2.8", "mode", "C14-readonly-demo");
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
    public ResponseEntity<Object> session(@RequestParam("duty") String duty) {
        OntologyDtos.SessionView s = query.session(duty);
        return s == null ? domainError(401, "A2", "未知履职身份，无法建立会话") : ResponseEntity.ok(s);
    }

    @PostMapping("/session/switch")
    public ResponseEntity<Object> switchDuty(@RequestParam("duty") String duty) {
        OntologyDtos.SessionView s = query.switchDuty(duty);
        return s == null ? domainError(401, "A2", "未知履职身份，无法换发会话") : ResponseEntity.ok(s);
    }

    // --- 各上下文只读投影 ---
    @GetMapping("/users")
    public List<OntologyDtos.User> users() { return query.users(); }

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

    @GetMapping("/tenants")
    public List<OntologyDtos.Tenant> tenants() { return query.tenants(); }

    @GetMapping("/packages")
    public List<OntologyDtos.Package> packages() { return query.packages(); }

    @GetMapping("/files")
    public List<OntologyDtos.FileResource> files() { return query.files(); }

    @GetMapping("/configs")
    public List<OntologyDtos.SystemConfig> configs() { return query.systemConfigs(); }

    @GetMapping("/login-logs")
    public List<OntologyDtos.LoginLog> loginLogs() { return query.loginLogs(); }

    /** A17 服务端兜底：非 AUDIT_ADMIN 一律 403，不返回任何明细（前端隐藏只是 UX，不是鉴权） */
    @GetMapping("/operation-logs")
    public ResponseEntity<Object> operationLogs(
            @RequestHeader(value = "X-Active-Duty", required = false) String duty) {
        if (!"AUDIT_ADMIN".equals(duty)) {
            return domainError(403, "A17",
                    "A17 审计独占：完整明细读权限仅 AUDIT_ADMIN（C10 映射 403）");
        }
        return ResponseEntity.ok(query.operationLogs(duty));
    }

    private ResponseEntity<Object> domainError(int status, String axiom, String message) {
        return ResponseEntity.status(status)
                .body(Map.of("status", status, "axiom", axiom, "message", message));
    }
}
