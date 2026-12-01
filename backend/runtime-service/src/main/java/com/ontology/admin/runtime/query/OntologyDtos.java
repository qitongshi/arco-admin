/**
 * 只读查询投影 DTO —— 字段名严格等于本体 V2.8 §3 的 DataProperty 名。
 *
 * <p>按 C14：查询投影与 domain 分离，不作为聚合字段、不反向推导实体；
 * DTO 不是数据库映射。枚举值域用 String 承载，中文 label 一律由字典上下文下发（A9），
 * 前端不得硬编码。</p>
 */
package com.ontology.admin.runtime.query;

import java.util.List;
import java.util.Map;

public final class OntologyDtos {

    private OntologyDtos() {}

    public record DictionaryType(
            String dictTypeId, String dictTypeCode, String dictTypeName, boolean builtIn) {}

    public record DictionaryItem(
            String dictItemId, String dictTypeId, String itemLabel, String itemValue,
            int sortOrder, String status) {}

    public record Permission(
            String permissionId, String permKey, String permType, String permName) {}

    public record Menu(
            String menuId, String parentId, String menuName, String routePath,
            String componentPath, String permKey, int sortOrder, boolean visible, String status) {}

    public record Tenant(
            String tenantId, String tenantCode, String tenantName, String status,
            String expireAt, String packageId) {}

    public record Package(
            String packageId, String packageName, Map<String, Object> capabilityQuota) {}

    public record UserIdentity(
            String identityId, String email, String mobile, String identityStatus,
            boolean realNameVerified) {}

    public record Organization(
            String orgId, String tenantId, String parentId, String orgName, String orgPath,
            int sortOrder, String status, String effectiveStatus) {}

    public record User(
            String userId, String identityId, String tenantId, String orgId,
            String username, String nickname, String userType, String status, String lockedUntil) {}

    public record Role(
            String roleId, String tenantId, String roleName, String roleKey,
            String adminDutyType, String dutyScope, String dataScope,
            String status, boolean builtIn) {}

    public record FileResource(
            String fileId, String tenantId, String fileName, String storageKey,
            String mimeType, long fileSize, String bizModule, String uploadedBy) {}

    /** A23 款 2：costMs ∈ {-1} ∪ [0,+∞)，-1 是未知哨兵，不得参与聚合/排序/告警 */
    public record OperationLog(
            String logId, String tenantId, String identityId, String userId, String username,
            String module, String operation, String requestUri, String httpMethod,
            String requestParams, String resultStatus, String errorMsg,
            long costMs, String occurredAt) {}

    public record LoginLog(
            String logId, String identityId, String userId, String username, String tenantId,
            String activeDuty, String loginType, String ip, String userAgent,
            String location, String resultStatus, String occurredAt) {}

    /** C04：SystemConfig 本体六属性，不含 tenantId */
    public record SystemConfig(
            String configId, String configKey, String configValue,
            String valueType, String scope, String description) {}

    /** A2/A14：permKeys 来自服务端会话态投影，不从 token 解析 */
    public record SessionView(
            String identityId, String userId, String username, String nickname,
            String activeTenantId, String tenantCode, String activeDuty, String dutyScope,
            List<String> permKeys, int permVersion) {}
}
