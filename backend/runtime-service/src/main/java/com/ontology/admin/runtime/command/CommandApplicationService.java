/**
 * 命令侧应用服务（C18 interfaces 装配 + C19 生产适配器前置编排）。
 *
 * <p>职责严格限于编排：从 demo 可变仓储读取投影 → 用本体属性还原领域聚合 → 调用聚合内
 * 写方法（A11 状态机 / A22 幂等 / A10 类型匹配 / A12 逻辑删 / A7 单向终态全部在 domain 内执行，
 * application 不重写业务规则）→ 把聚合新状态写回投影 → 按 A8 append-only 追加 OperationLog 留痕。
 * 领域规则违反（DomainRuleViolation）原样上抛，由 Controller 按 C10 映射为 HTTP 状态码。</p>
 *
 * <p>V3.0 单租户：无租户维度、无 PLATFORM 哨兵、无域隔离规约。</p>
 */
package com.ontology.admin.runtime.command;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ontology.admin.auth.domain.model.member.MemberStatus;
import com.ontology.admin.auth.domain.model.member.User;
import com.ontology.admin.auth.domain.model.shared.IdentityId;
import com.ontology.admin.auth.domain.model.shared.UserId;
import com.ontology.admin.common.domain.AggregateRoot;
import com.ontology.admin.common.domain.CallContext;
import com.ontology.admin.common.domain.DomainEvent;
import com.ontology.admin.config.domain.model.SystemConfig;
import com.ontology.admin.config.domain.model.shared.ConfigId;
import com.ontology.admin.config.domain.model.shared.ConfigKey;
import com.ontology.admin.config.domain.model.shared.TypedValue;
import com.ontology.admin.config.domain.model.shared.ValueType;
import com.ontology.admin.config.domain.service.ConfigKeyCatalogSpec;
import com.ontology.admin.config.domain.service.Ports;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class CommandApplicationService {

    private final DemoCommandRepository repo;

    public CommandApplicationService(DemoCommandRepository repo) {
        this.repo = repo;
    }

    // ==================== 用户：A11 状态机 + A22 幂等 ====================

    /** 编辑昵称。User.changeNickname 无事件；同值由聚合归一，仍按 A8 留痕一次操作事实 */
    public ObjectNode editUserNickname(String userId, String nickname) {
        ObjectNode row = require(repo.find("users", "userId", userId), "用户", userId);
        User user = restoreUser(row);
        String before = user.nickname();
        user.changeNickname(nickname);
        if (!before.equals(nickname)) {
            row.put("nickname", nickname);
            trace(user, "User", "编辑昵称", "PUT /api/v1/users/" + userId + "/nickname",
                    "REQUESTED", before + " -> " + nickname, row);
        } else {
            trace(null, "User", "编辑昵称(幂等)", "PUT /api/v1/users/" + userId + "/nickname",
                    "NOOP", "A22 同值无操作", row);
        }
        pullEvents(user);
        return row;
    }

    /** 停用用户：A11 状态机；重复停用走 A22 幂等 */
    public ObjectNode disableUser(String userId) {
        ObjectNode row = require(repo.find("users", "userId", userId), "用户", userId);
        User user = restoreUser(row);
        if (user.status().name().equals("DISABLED")) {
            trace(null, "User", "停用(幂等)", "POST /api/v1/users/" + userId + "/disable",
                    "NOOP", "A22 重复停用无操作", row);
            return row;
        }
        user.disable();
        row.put("status", user.status().name());
        trace(user, "User", "停用用户", "POST /api/v1/users/" + userId + "/disable",
                "REQUESTED", "", row);
        pullEvents(user);
        return row;
    }

    /** 启用用户：A11 状态机 DISABLED→ACTIVE */
    public ObjectNode enableUser(String userId) {
        ObjectNode row = require(repo.find("users", "userId", userId), "用户", userId);
        User user = restoreUser(row);
        if (user.status().name().equals("ACTIVE")) {
            trace(null, "User", "启用(幂等)", "POST /api/v1/users/" + userId + "/enable",
                    "NOOP", "A22 重复启用无操作", row);
            return row;
        }
        user.enable();
        row.put("status", user.status().name());
        trace(user, "User", "启用用户", "POST /api/v1/users/" + userId + "/enable",
                "REQUESTED", "", row);
        pullEvents(user);
        return row;
    }

    private User restoreUser(ObjectNode row) {
        return User.restore(
                new UserId(row.path("userId").asText()),
                new IdentityId(row.path("identityId").asText()),
                row.path("username").asText(),
                row.path("nickname").asText(),
                new com.ontology.admin.auth.domain.model.shared.OrgId(row.path("orgId").asText()),
                MemberStatus.valueOf(row.path("status").asText()),
                row.hasNonNull("lockedUntil") ? Instant.parse(row.path("lockedUntil").asText()) : null,
                0L);
    }

    // ==================== 系统配置：A22 幂等 + A10 类型匹配 ====================

    /** 修改配置值。A10 由 TypedValue 构造校验，A22 在 SystemConfig.changeValue 内执行 */
    public ObjectNode changeConfigValue(String configId, String newValue) {
        ObjectNode row = require(repo.find("systemConfigs", "configId", configId), "配置", configId);
        String valueType = row.path("valueType").asText();
        String oldValue = row.path("configValue").asText();
        ConfigKey key = new ConfigKey(row.path("configKey").asText());
        SystemConfig config = SystemConfig.restore(
                new ConfigId(configId), key,
                new TypedValue(ValueType.valueOf(valueType), oldValue),
                row.path("description").asText(), 0L);

        CallContext ctx = CallContext.forSystemOperation();
        config.changeValue(new TypedValue(ValueType.valueOf(valueType), newValue), ctx,
                acceptingCatalog(key), Instant.now());

        if (!oldValue.equals(newValue)) {
            row.put("configValue", newValue);
            trace(config, "SystemConfig", "修改配置值", "PUT /api/v1/configs/" + configId,
                    "REQUESTED", key.value() + ": " + oldValue + " -> " + newValue, row);
        } else {
            trace(null, "SystemConfig", "修改配置值(幂等)", "PUT /api/v1/configs/" + configId,
                    "NOOP", "A22 同值无操作", row);
        }
        pullEvents(config);
        return row;
    }

    /** demo 目录规约：demo-data.json 中所有已存在 configKey 均视为已知目录项 */
    private ConfigKeyCatalogSpec acceptingCatalog(ConfigKey current) {
        return new ConfigKeyCatalogSpec(new Ports.ConfigKeyCatalogPort() {
            @Override public boolean isKnown(ConfigKey key) {
                if (key.equals(current)) return true;
                return repo.find("systemConfigs", "configKey", key.value()) != null;
            }
            @Override public boolean allowsRuntimeCreation() { return false; }
        });
    }

    // ==================== 文件：A12 逻辑删除 + A22 幂等 ====================

    /** 删除文件（逻辑删除） */
    public ObjectNode deleteFile(String fileId) {
        ObjectNode row = require(repo.find("files", "fileId", fileId), "文件", fileId);
        String storage = row.path("storageKey").asText();
        int slash = storage.indexOf('/');
        String bucket = slash > 0 ? storage.substring(0, slash) : storage;
        String objectKey = slash > 0 ? storage.substring(slash + 1) : "";
        com.ontology.admin.file.domain.model.FileResource file =
                com.ontology.admin.file.domain.model.FileResource.restore(
                        new com.ontology.admin.file.domain.model.shared.FileId(fileId),
                        row.path("fileName").asText(),
                        new com.ontology.admin.file.domain.model.shared.StorageKey(bucket, objectKey),
                        new com.ontology.admin.file.domain.model.shared.MimeType(row.path("mimeType").asText()),
                        new com.ontology.admin.file.domain.model.shared.FileSize(row.path("fileSize").asLong()),
                        row.path("bizModule").asText(), row.path("uploadedBy").asText(),
                        false, 0L);
        CallContext ctx = CallContext.forSystemOperation();
        file.markDeleted(ctx, Instant.now());

        row.put("_deleted", true);
        trace(file, "FileResource", "逻辑删除文件", "DELETE /api/v1/files/" + fileId,
                "REQUESTED", storage, row);
        pullEvents(file);
        return row;
    }

    // ==================== 组织：A7 单向终态 + A20 根组织不可停用 ====================

    /** 停用组织：A7 单向终态 ENABLED→DISABLED；有效停用分支由前端灰显（R1） */
    public ObjectNode disableOrganization(String orgId) {
        ObjectNode row = require(repo.find("organizations", "orgId", orgId), "组织", orgId);
        String status = row.path("status").asText();
        if ("DISABLED".equals(status)) {
            trace(null, "Organization", "停用(幂等)", "POST /api/v1/organizations/" + orgId + "/disable",
                    "NOOP", "A7 已为终态，幂等无操作", row);
            return row;
        }
        com.ontology.admin.org.domain.model.Organization org =
                com.ontology.admin.org.domain.model.Organization.restore(
                        new com.ontology.admin.org.domain.model.shared.OrgId(orgId),
                        row.hasNonNull("parentId")
                                ? new com.ontology.admin.org.domain.model.shared.OrgId(row.path("parentId").asText()) : null,
                        row.path("orgName").asText(),
                        new com.ontology.admin.org.domain.model.shared.OrgPath(row.path("orgPath").asText()),
                        row.path("sortOrder").asInt(),
                        com.ontology.admin.org.domain.model.shared.OrgStatus.valueOf(status),
                        null, false, 0L);
        org.disable(Instant.now());
        row.put("status", "DISABLED");
        row.put("effectiveStatus", "DISABLED");
        trace(org, "Organization", "停用组织", "POST /api/v1/organizations/" + orgId + "/disable",
                "REQUESTED", "", row);
        pullEvents(org);
        return row;
    }

    // ==================== A8 审计留痕 / 公共 ====================

    private void pullEvents(AggregateRoot<?> agg) {
        if (agg == null) return;
        List<DomainEvent> events = agg.pullDomainEvents();
        for (DomainEvent e : events) {
            if (e == null) continue;
        }
    }

    private void trace(AggregateRoot<?> agg, String module, String operation, String uri,
                       String result, String detail, ObjectNode subject) {
        String happenedAt = Instant.now().toString();
        ObjectNode log = repo.mapper().createObjectNode();
        log.put("logId", "l-" + UUID.randomUUID().toString().substring(0, 8));
        log.put("identityId", "");
        log.put("userId", "");
        log.put("username", "runtime-demo");
        log.put("module", module);
        log.put("operation", operation);
        log.put("requestUri", uri);
        log.put("httpMethod", uri.split(" ")[0]);
        log.put("requestParams", detail == null ? "" : detail);
        log.put("resultStatus", result);
        log.put("errorMsg", "");
        log.put("costMs", -1);              // A23：-1 未知哨兵，不参与任何聚合
        log.put("occurredAt", happenedAt);
        repo.appendOperationLog(log);
    }

    private ObjectNode require(ObjectNode node, String label, String id) {
        if (node == null) throw new com.ontology.admin.common.domain.DomainRuleViolation(
                "A0", label + "不存在: " + id);
        return node;
    }
}
