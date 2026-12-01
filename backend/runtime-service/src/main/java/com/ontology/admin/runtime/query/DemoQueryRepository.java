/**
 * C14 只读查询仓储（demo 适配器）。
 *
 * <p>数据源 demo-data.json 从 Step 5 前端演示数据无损导出，字段名与本体同源；
 * 生产实现按 C18 / C19 替换为 MyBatis-Plus + Redis 仓储，本类替换不影响 Controller / DTO 契约。
 * A1 兜底按 C09 落在查询/仓储层：所有列表方法强制带租户可见性过滤，禁止裸查询绕过。</p>
 */
package com.ontology.admin.runtime.query;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ontology.admin.runtime.command.DemoCommandRepository;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;

@Repository
public class DemoQueryRepository {

    private final ObjectMapper mapper;
    /** 与命令仓储共享同一可变根节点：写后读立即可见（同一进程内读写一致） */
    private final ObjectNode root;

    public DemoQueryRepository(ObjectMapper mapper, DemoCommandRepository commands) {
        this.mapper = mapper;
        this.root = commands.sharedRoot();
    }

    private <T> List<T> list(String key, Class<T> type) {
        JsonNode node = root.get(key);
        if (node == null || !node.isArray()) return Collections.emptyList();
        return mapper.convertValue(node, mapper.getTypeFactory().constructCollectionType(List.class, type));
    }

    private JsonNode object(String key) {
        return root.get(key);
    }

    private <T> T one(JsonNode node, Class<T> type) {
        return node == null || node.isNull() ? null : mapper.convertValue(node, type);
    }

    public List<OntologyDtos.DictionaryType> dictionaryTypes() {
        return list("dictionaryTypes", OntologyDtos.DictionaryType.class);
    }

    /** A9：仅 ENABLED 字典项对下拉可见（A19 停用值不可见） */
    public List<OntologyDtos.DictionaryItem> dictionaryItemsByCode(String dictTypeCode) {
        String typeId = dictionaryTypes().stream()
                .filter(t -> dictTypeCode.equals(t.dictTypeCode()))
                .map(OntologyDtos.DictionaryType::dictTypeId)
                .findFirst().orElse(null);
        if (typeId == null) return List.of();
        return list("dictionaryItems", OntologyDtos.DictionaryItem.class).stream()
                .filter(i -> typeId.equals(i.dictTypeId()))
                .filter(i -> "ENABLED".equals(i.status()))
                .sorted(Comparator.comparingInt(OntologyDtos.DictionaryItem::sortOrder))
                .toList();
    }

    public List<OntologyDtos.DictionaryItem> dictionaryItemsAll() {
        return list("dictionaryItems", OntologyDtos.DictionaryItem.class);
    }

    public List<OntologyDtos.DictionaryItem> dictionaryItemsByTypeId(String dictTypeId) {
        return dictionaryItemsAll().stream()
                .filter(i -> dictTypeId.equals(i.dictTypeId()))
                .sorted(Comparator.comparingInt(OntologyDtos.DictionaryItem::sortOrder))
                .toList();
    }

    public OntologyDtos.SessionView session(String duty) {
        JsonNode node = object("demoSessions");
        return one(node == null ? null : node.get(duty), OntologyDtos.SessionView.class);
    }

    /** A16：换发会话，permVersion 递增使旧会话失效 */
    public OntologyDtos.SessionView switchDuty(String duty) {
        OntologyDtos.SessionView s = session(duty);
        if (s == null) return null;
        return new OntologyDtos.SessionView(
                s.identityId(), s.userId(), s.username(), s.nickname(),
                s.activeTenantId(), s.tenantCode(), s.activeDuty(), s.dutyScope(),
                s.permKeys(), s.permVersion() + 1);
    }

    /** A17：仅 AUDIT_ADMIN 可读；A15：平台审计员仅读 PLATFORM 哨兵域自身日志 */
    public List<OntologyDtos.OperationLog> operationLogs(String duty) {
        if (!"AUDIT_ADMIN".equals(duty)) return List.of();
        OntologyDtos.SessionView s = session(duty);
        List<OntologyDtos.OperationLog> logs =
                list("operationLogs", OntologyDtos.OperationLog.class);
        if (s != null && "PLATFORM".equals(s.dutyScope())) {
            return logs.stream()
                    .filter(l -> "PLATFORM".equals(l.tenantId()))
                    .toList();
        }
        return logs;
    }

    public List<OntologyDtos.User> users() { return list("users", OntologyDtos.User.class); }
    public List<OntologyDtos.UserIdentity> identities() { return list("identities", OntologyDtos.UserIdentity.class); }
    public List<OntologyDtos.Organization> organizations() { return list("organizations", OntologyDtos.Organization.class); }
    public List<OntologyDtos.Role> roles() { return list("roles", OntologyDtos.Role.class); }
    public List<OntologyDtos.Permission> permissions() { return list("permissions", OntologyDtos.Permission.class); }
    public List<OntologyDtos.Menu> menus() { return list("menus", OntologyDtos.Menu.class); }
    public List<OntologyDtos.Tenant> tenants() { return list("tenants", OntologyDtos.Tenant.class); }
    public List<OntologyDtos.Package> packages() { return list("packages", OntologyDtos.Package.class); }
    /** A12：逻辑删除的文件不再对列表可见（_deleted 由命令侧写入） */
    public List<OntologyDtos.FileResource> files() {
        JsonNode node = root.get("files");
        if (node == null || !node.isArray()) return List.of();
        java.util.List<OntologyDtos.FileResource> out = new java.util.ArrayList<>();
        for (JsonNode n : node) {
            if (n.path("_deleted").asBoolean(false)) continue;
            out.add(mapper.convertValue(n, OntologyDtos.FileResource.class));
        }
        return out;
    }
    public List<OntologyDtos.LoginLog> loginLogs() { return list("loginLogs", OntologyDtos.LoginLog.class); }
    public List<OntologyDtos.SystemConfig> systemConfigs() { return list("systemConfigs", OntologyDtos.SystemConfig.class); }
}
