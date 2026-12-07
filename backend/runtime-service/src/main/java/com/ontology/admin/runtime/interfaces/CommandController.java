/**
 * 命令侧 REST 接口（C18 interfaces 装配子集）。
 *
 * <p>写操作统一走 CommandApplicationService 编排领域聚合；业务规则违反由 C10 映射为
 * HTTP 状态码，错误体 {status, axiom, message} 与前端 ApiError 同源。
 * 本版为 demo 命令适配器（内存可变、重启丢失），生产按 C19 替换 application/infrastructure，
 * Controller 契约与本体属性不变。</p>
 */
package com.ontology.admin.runtime.interfaces;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ontology.admin.common.domain.DomainErrorMapping;
import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.runtime.command.CommandApplicationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@CrossOrigin(origins = {
        "http://localhost:3000", "http://127.0.0.1:3000",
        "https://ace87d23c96ecb580.app.workbuddy.host"
})
public class CommandController {

    private final CommandApplicationService commands;

    public CommandController(CommandApplicationService commands) {
        this.commands = commands;
    }

    // --- 用户：A11 状态机 + A22 幂等 ---
    @PutMapping("/users/{userId}/nickname")
    public ResponseEntity<Object> editNickname(
            @PathVariable("userId") String userId,
            @RequestParam("nickname") String nickname) {
        return run(() -> commands.editUserNickname(userId, nickname));
    }

    @PostMapping("/users/{userId}/disable")
    public ResponseEntity<Object> disableUser(@PathVariable("userId") String userId) {
        return run(() -> commands.disableUser(userId));
    }

    @PostMapping("/users/{userId}/enable")
    public ResponseEntity<Object> enableUser(@PathVariable("userId") String userId) {
        return run(() -> commands.enableUser(userId));
    }

    // --- 用户：V3.1 管理性写能力补全 ---
    @PostMapping("/users")
    public ResponseEntity<Object> createUser(@RequestBody Map<String, String> body) {
        return run(() -> commands.createUser(
                body.get("username"), body.get("nickname"), body.get("orgId"),
                body.get("email"), body.get("mobile"), body.get("password")));
    }

    @PutMapping("/users/{userId}/profile")
    public ResponseEntity<Object> editProfile(
            @PathVariable("userId") String userId, @RequestBody Map<String, String> body) {
        return run(() -> commands.editUserProfile(
                userId, body.get("nickname"), body.get("orgId"),
                body.get("email"), body.get("mobile")));
    }

    @PostMapping("/users/{userId}/lock")
    public ResponseEntity<Object> lockUser(
            @PathVariable("userId") String userId, @RequestBody Map<String, String> body) {
        return run(() -> commands.lockUser(userId, body.get("until")));
    }

    @PostMapping("/users/{userId}/unlock")
    public ResponseEntity<Object> unlockUser(@PathVariable("userId") String userId) {
        return run(() -> commands.unlockUser(userId));
    }

    @PutMapping("/users/{userId}/password")
    public ResponseEntity<Object> resetPassword(
            @PathVariable("userId") String userId, @RequestBody Map<String, String> body) {
        return run(() -> commands.resetUserPassword(userId, body.get("newPassword")));
    }

    // --- 系统配置：A22 幂等 + A10 + A16 ---
    @PutMapping("/configs/{configId}")
    public ResponseEntity<Object> changeConfig(
            @PathVariable("configId") String configId,
            @RequestParam("value") String value) {
        return run(() -> commands.changeConfigValue(configId, value));
    }

    // --- 文件：A12 逻辑删除 + A22 幂等 ---
    @DeleteMapping("/files/{fileId}")
    public ResponseEntity<Object> deleteFile(@PathVariable("fileId") String fileId) {
        return run(() -> commands.deleteFile(fileId));
    }

    // --- 组织：A7 单向终态 ---
    @PostMapping("/organizations/{orgId}/disable")
    public ResponseEntity<Object> disableOrganization(@PathVariable("orgId") String orgId) {
        return run(() -> commands.disableOrganization(orgId));
    }

    /** 统一执行 + C10 异常映射 */
    private ResponseEntity<Object> run(java.util.function.Supplier<ObjectNode> action) {
        try {
            return ResponseEntity.ok(action.get());
        } catch (DomainRuleViolation v) {
            DomainErrorMapping.HttpError h = DomainErrorMapping.of(v);
            return ResponseEntity.status(h.status())
                    .body(Map.of("status", h.status(), "axiom", h.axiom(), "message", h.message()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "status", 400, "axiom", "A10", "message", e.getMessage()));
        }
    }
}
