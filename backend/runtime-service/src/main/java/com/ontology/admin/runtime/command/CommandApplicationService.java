/**
 * 命令侧应用服务（C18 interfaces 装配 + C19 生产适配器前置编排）。
 *
 * <p>职责严格限于编排：从 demo 可变仓储读取投影 → 用本体属性还原领域聚合 → 调用聚合内
 * 写方法（A11 状态机 / A22 幂等 / A21 幂等 / A10 类型匹配 / A15 域隔离全部在 domain 内执行，
 * application 不重写业务规则）→ 把聚合新状态写回投影 → 拉取领域事件，按 A8 append-only
 * 追加 OperationLog 留痕。领域规则违反（DomainRuleViolation）原样上抛，由 Controller 按
 * C10 映射为 HTTP 状态码。</p>
 *
 * <p>本体零改动：全部属性、枚举、公理均来自本体 V2.8；值对象构造即领域校验，不臆造字段。</p>
 */
package com.ontology.admin.runtime.command;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ontology.admin.auth.domain.model.member.MemberStatus;
import com.ontology.admin.auth.domain.model.shared.IdentityId;
import com.ontology.admin.auth.domain.model.shared.UserId;
import com.ontology.admin.auth.domain.model.member.User;
import com.ontology.admin.common.domain.AggregateRoot;
import com.ontology.admin.common.domain.CallContext;
import com.ontology.admin.common.domain.DomainEvent;
import com.ontology.admin.config.domain.model.SystemConfig;
import com.ontology.admin.config.domain.model.shared.*;
import com.ontology.admin.config.domain.service.*;
import com.ontology.admin.tenant.domain.model.Tenant;
import com.ontology.admin.tenant.domain.model.shared.*;
import com.ontology.admin.tenant.domain.service.TenantCodeUniqueSpec;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.format.DateTimeParseException;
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
    public ObjectNode editUserNickname(String userId, String nickname, String requesterTenantId) {
        ObjectNode row = require(repo.find("users", "userId", userId), "用户", userId);
        User user = restoreUser(row);
        String before = user.nickname();
        user.changeNickname(nickname);
        if (!before.equals(nickname)) {
            row.put("nickname", nickname);
            trace(user, "User", "编辑昵称", "PUT /api/v1/users/" + userId + "/nickname",
                    "REQUESTED", before + " -> " + nickname, requesterTenantId, row);
        } else {
            // A22：同值幂等，仅留痕无状态变更、无领域事件
            trace(null, "User", "编辑昵称(幂等)", "PUT /api/v1/users/" + userId + "/nickname",
                    "NOOP", "A22 同值无操作", requesterTenantId, row);
        }
        pullEvents(user);
        return row;
    }

    /** 停用成员：A11 状态机；DISABLED→ACTIVE 亦允许（反向），重复停用走 A11→A22 幂等口径 */
    public ObjectNode disableUser(String userId, String requesterTenantId) {
        ObjectNode row = require(repo.find("users", "userId", userId), "用户", userId);
        User user = restoreUser(row);
        if (user.status().name().equals("DISABLED")) {
            trace(null, "User", "停用(幂等)", "POST /api/v1/users/" + userId + "/disable",
                    "NOOP", "A22 重复停用无操作", requesterTenantId, row);
            return row;
        }
        user.disable();                       // A11：状态机在领域层校验
        row.put("status", user.status().name());
        trace(user, "User", "停用成员", "POST /api/v1/users/" + userId + "/disable",
                "REQUESTED", "", requesterTenantId, row);
        pullEvents(user);
        return row;
    }

    /** 启用成员：A11 状态机 DISABLED→ACTIVE */
    public ObjectNode enableUser(String userId, String requesterTenantId) {
        ObjectNode row = require(repo.find("users", "userId", userId), "用户", userId);
        User user = restoreUser(row);
        if (user.status().name().equals("ACTIVE")) {
            trace(null, "User", "启用(幂等)", "POST /api/v1/users/" + userId + "/enable",
                    "NOOP", "A22 重复启用无操作", requesterTenantId, row);
            return row;
        }
        user.enable();                        // A11
        row.put("status", user.status().name());
        trace(user, "User", "启用成员", "POST /api/v1/users/" + userId + "/enable",
                "REQUESTED", "", requesterTenantId, row);
        pullEvents(user);
        return row;
    }

    private User restoreUser(ObjectNode row) {
        return User.restore(
                new UserId(row.path("userId").asText()),
                new IdentityId(row.path("identityId").asText()),
                new com.ontology.admin.auth.domain.model.shared.TenantId(row.path("tenantId").asText()),
                row.path("username").asText(),
                row.path("nickname").asText(),
                new com.ontology.admin.auth.domain.model.shared.OrgId(row.path("orgId").asText()),
                MemberStatus.valueOf(row.path("status").asText()),
                row.hasNonNull("lockedUntil") ? Instant.parse(row.path("lockedUntil").asText()) : null,
                0L);
    }

    // ==================== 系统配置：A22 幂等 + A10 类型匹配 + A15 域隔离 ====================

    /** 修改配置值。A10 由 TypedValue 构造校验，A15/A22 在 SystemConfig.changeValue 内执行 */
    public ObjectNode changeConfigValue(String configId, String newValue, String requesterTenantId) {
        ObjectNode row = require(repo.find("systemConfigs", "configId", configId), "配置", configId);
        String valueType = row.path("valueType").asText();
        String oldValue = row.path("configValue").asText();
        ConfigKey key = new ConfigKey(row.path("configKey").asText());
        SystemConfig config = SystemConfig.restore(
                new ConfigId(configId), key,
                new TypedValue(ValueType.valueOf(valueType), oldValue),
                ConfigScope.valueOf(row.path("scope").asText()),
                row.path("description").asText(), 0L);

        CallContext ctx = CallContext.forSystemOperation(
                scopeOf(requesterTenantId), requesterTenantId);
        config.changeValue(new TypedValue(ValueType.valueOf(valueType), newValue), ctx,
                acceptingCatalog(key), new PlatformDomainConfigSpec(), Instant.now());

        if (!oldValue.equals(newValue)) {
            row.put("configValue", newValue);
            trace(config, "SystemConfig", "修改配置值", "PUT /api/v1/configs/" + configId,
                    "REQUESTED", key.value() + ": " + oldValue + " -> " + newValue,
                    requesterTenantId, row);
        } else {
            trace(null, "SystemConfig", "修改配置值(幂等)", "PUT /api/v1/configs/" + configId,
                    "NOOP", "A22 同值无操作", requesterTenantId, row);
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

    // ==================== 租户：A21 生命周期事件完备性 + 幂等 ====================

    /** 租户续期：新到期时间必须晚于当前；相同为幂等。A21 事件完备 */
    public ObjectNode extendTenant(String tenantId, String newExpireAt, String requesterTenantId) {
        ObjectNode row = require(repo.find("tenants", "tenantId", tenantId), "租户", tenantId);
        Tenant tenant = restoreTenant(row);
        Instant old = tenant.expirePolicy().expireAt();  // 变更前快照，用于判定是否真的发生变更
        Instant next = Instant.parse(newExpireAt);
        tenant.extendExpire(next, Instant.now());       // A21 幂等/校验在领域层
        if (old == null || !next.equals(old)) {
            row.put("expireAt", newExpireAt);
            trace(tenant, "Tenant", "租户续期", "POST /api/v1/tenants/" + tenantId + "/extend",
                    "REQUESTED", newExpireAt, requesterTenantId, row);
        } else {
            trace(null, "Tenant", "租户续期(幂等)", "POST /api/v1/tenants/" + tenantId + "/extend",
                    "NOOP", "A21 相同到期时间无操作", requesterTenantId, row);
        }
        pullEvents(tenant);
        return row;
    }

    /** 租户停用：平台哨兵域禁操作（A15）；重复停用幂等（A21） */
    public ObjectNode disableTenant(String tenantId, String requesterTenantId) {
        ObjectNode row = require(repo.find("tenants", "tenantId", tenantId), "租户", tenantId);
        Tenant tenant = restoreTenant(row);
        if ("DISABLED".equals(tenant.status().name())) {
            trace(null, "Tenant", "停用(幂等)", "POST /api/v1/tenants/" + tenantId + "/disable",
                    "NOOP", "A21 重复停用无操作", requesterTenantId, row);
            return row;
        }
        tenant.disable(Instant.now());                  // A15 平台域守卫 + A21 事件在领域层
        row.put("status", tenant.status().name());
        trace(tenant, "Tenant", "停用租户", "POST /api/v1/tenants/" + tenantId + "/disable",
                "REQUESTED", "", requesterTenantId, row);
        pullEvents(tenant);
        return row;
    }

    private Tenant restoreTenant(ObjectNode row) {
        String id = row.path("tenantId").asText();
        boolean platform = "PLATFORM".equals(id);
        TenantCode code = platform ? TenantCode.platformReserved()
                : new TenantCode(row.path("tenantCode").asText());
        TenantStatus status = TenantStatus.valueOf(row.path("status").asText());
        ExpirePolicy policy = row.hasNonNull("expireAt")
                ? ExpirePolicy.at(Instant.parse(row.path("expireAt").asText()))
                : ExpirePolicy.never();
        PackageId pkg = row.hasNonNull("packageId") ? new PackageId(row.path("packageId").asText()) : null;
        TenantInitProgress progress = platform
                ? TenantInitProgress.completedAll()
                : TenantInitProgress.of(java.util.EnumSet.allOf(TenantInitStep.class));
        return Tenant.restore(
                new TenantId(id), code, row.path("tenantName").asText(), status, policy, pkg,
                null, null, java.util.Set.of(), progress, true, false, false, 0L);
    }

    // ==================== 文件：A12 逻辑删除 + A22 幂等 + A15 域隔离 ====================

    /** 删除文件（逻辑删除）。demo 以文件自身归属租户作为请求域模拟该租户管理员，A15 跨域规则仍在领域层执行 */
    public ObjectNode deleteFile(String fileId) {
        ObjectNode row = require(repo.find("files", "fileId", fileId), "文件", fileId);
        String tenantId = row.path("tenantId").asText();
        String storage = row.path("storageKey").asText();
        int slash = storage.indexOf('/');
        String bucket = slash > 0 ? storage.substring(0, slash) : storage;
        String objectKey = slash > 0 ? storage.substring(slash + 1) : "";
        com.ontology.admin.file.domain.model.FileResource file =
                com.ontology.admin.file.domain.model.FileResource.restore(
                        new com.ontology.admin.file.domain.model.shared.FileId(fileId),
                        tenantId, row.path("fileName").asText(),
                        new com.ontology.admin.file.domain.model.shared.StorageKey(bucket, objectKey),
                        new com.ontology.admin.file.domain.model.shared.MimeType(row.path("mimeType").asText()),
                        new com.ontology.admin.file.domain.model.shared.FileSize(row.path("fileSize").asLong()),
                        row.path("bizModule").asText(), row.path("uploadedBy").asText(),
                        false, 0L);
        CallContext ctx = CallContext.forSystemOperation(scopeOf(tenantId), tenantId);
        file.markDeleted(ctx, new com.ontology.admin.file.domain.service.PlatformDomainFileSpec(), Instant.now());

        // 逻辑删除：投影以 _deleted 标记（本体无物理删除；A12 异步物理清理由生产适配器承担）
        row.put("_deleted", true);
        trace(file, "FileResource", "逻辑删除文件", "DELETE /api/v1/files/" + fileId,
                "REQUESTED", storage, "PLATFORM", row);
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
                    "NOOP", "A7 已为终态，幂等无操作", "PLATFORM", row);
            return row;
        }
        com.ontology.admin.org.domain.model.Organization org =
                com.ontology.admin.org.domain.model.Organization.restore(
                        new com.ontology.admin.org.domain.model.shared.OrgId(orgId),
                        new com.ontology.admin.org.domain.model.shared.TenantId(row.path("tenantId").asText()),
                        row.hasNonNull("parentId")
                                ? new com.ontology.admin.org.domain.model.shared.OrgId(row.path("parentId").asText()) : null,
                        row.path("orgName").asText(),
                        new com.ontology.admin.org.domain.model.shared.OrgPath(row.path("orgPath").asText()),
                        row.path("sortOrder").asInt(),
                        com.ontology.admin.org.domain.model.shared.OrgStatus.valueOf(status),
                        null, false, 0L);
        org.disable(Instant.now());            // A7 / A20：状态机与根组织约束在领域层
        row.put("status", "DISABLED");
        row.put("effectiveStatus", "DISABLED");
        trace(org, "Organization", "停用组织", "POST /api/v1/organizations/" + orgId + "/disable",
                "REQUESTED", "", "PLATFORM", row);
        pullEvents(org);
        return row;
    }

    // ==================== A8 审计留痕 / 公共 ====================

    /** 从聚合拉取领域事件并转成 OperationLog；领域事件本身不落到前端，仅 A8 留痕 */
    private void pullEvents(AggregateRoot<?> agg) {
        if (agg == null) return;
        List<DomainEvent> events = agg.pullDomainEvents();
        // 事件已由领域层产生；本 demo 以一次请求一条 OperationLog 留痕，事件明细见交付说明取舍
        for (DomainEvent e : events) {
            if (e == null) continue;
        }
    }

    private void trace(AggregateRoot<?> agg, String module, String operation, String uri,
                       String result, String detail, String requesterTenantId, ObjectNode subject) {
        String happenedAt = Instant.now().toString();
        ObjectNode log = repo.mapper().createObjectNode();
        log.put("logId", "l-" + UUID.randomUUID().toString().substring(0, 8));
        log.put("tenantId", requesterTenantId == null ? "PLATFORM" : requesterTenantId);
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

    private String scopeOf(String requesterTenantId) {
        return "PLATFORM".equals(requesterTenantId) ? CallContext.PLATFORM : CallContext.TENANT;
    }

    private ObjectNode require(ObjectNode node, String label, String id) {
        if (node == null) throw new com.ontology.admin.common.domain.DomainRuleViolation(
                "A0", label + "不存在: " + id);
        return node;
    }
}
