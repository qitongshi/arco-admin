package com.ontology.admin.common.domain;

import java.util.Objects;

/**
 * CallContext ——【C08 / 方案 A + 子决策 1 A】统一调用上下文。
 *
 * <p><b>定性：技术载体 / 规约输入，不是本体领域概念</b>。与 {@code RawRequest} /
 * {@code SanitizedRequest} / {@code AuditReadContext} 同款：它是把「谁在调用」这组字符串
 * 编组为一份不可变输入，供各上下文 domain 入口消费；本体 §3 没有 {@code CallContext} 这个
 * Class，§4 没有它的关系，§5 没有它的公理。故本类型<strong>不进本体、不升版本、不占公理号</strong>。
 *
 * <p><b>唯一注入通道</b>：由 <strong>application 层的单一装配点</strong>从服务端会话态
 * （{@code SessionState} / {@code ActiveDuty} / 薄 token 的 {@code identityId}，本体 A14）
 * 一次性解析后显式传入 domain。domain <strong>不读会话、不读 ThreadLocal、不开放新端口</strong>
 * （audit {@code Ports.java}「刻意不设的端口」结论保持）。
 *
 * <p><b>与 C07 的边界</b>：C07 / V2.8 的 {@code userId → identityId} 事件驱动本地映射快照
 * 只服务 Permission 授权链路（{@code DutyAssignmentPort}），本类型<strong>不依赖它</strong>——
 * 已认证请求的 {@code identityId} 本就在会话态内，两条链路不互相回退，也不把 {@code identityId}
 * 抬进授权端口签名（C07 第 1 拍已否决 C）。
 *
 * <p><b>一致性校验归属（C08 子决策 2 · 规约单点判定）</b>：本类构造只保证<strong>结构性自洽</strong>
 * ——字段齐备、非 {@code null}、不可变、字符串协议、系统态空串口径明确。
 * {@code dutyScope} 值域与 {@code dutyScope ↔ requesterTenantId ↔ targetTenantId} 的
 * <strong>业务一致性判定仍单点在</strong> {@code AuditReadPermissionSpec}（A17 /
 * {@code Axiom: AuditIsolation}）与 {@code PlatformDomain*Spec}（A1 / A15）；
 * application <strong>不重复实现、不省略</strong>。两处不是重复代码：一处是输入载体不变量，
 * 一处是领域规则。
 *
 * <p><b>无会话态场景</b>：系统 / 定时 / 批量 / 事件重放 / Saga 补偿由
 * {@link #forSystemOperation(String, String)} 显式构造，身份字段沿用 <strong>V2.1 / V2.2
 * 已登记的空串口径</strong>（「平台级 / 系统触发事件无操作人身份，A8 追溯由 infrastructure
 * 从 trace 补齐，Step 4 落地」）。这里只给既有口径一个显式构造入口，
 * <strong>不新增枚举 / 哨兵 / 异常码 / 公理 / 事件字段</strong>，不构成新业务规则。
 *
 * <p><b>刻意不动的两条边界</b>：① 第 1~12 组领域事件的 {@code identityId()} /
 * {@code dutyScope()} <strong>仍恒空串</strong>，本类型带身份字段不代表事件契约改变
 * （改事件契约需另行拍板，属重大决策）；② {@code AuditReadContext} 仍是 A17 专用规约输入，
 * 与本类型是「专用 / 通用」两个类型，统一的<strong>是注入通道与来源，不是类型数量</strong>。
 *
 * <p><b>C04 错配闭环</b>：{@code ConfigChanged.tenantId} 一律取
 * {@link #requesterTenantId()}；批量改 / 重放 / 补偿由 application 用
 * {@code forSystemOperation(dutyScope, targetTenantId)} <strong>显式指定目标租户</strong>，
 * 禁止取「当前登录态」隐式兜底。
 */
public final class CallContext implements ValueObject {

    /** 本体 A4-2 平台域哨兵 / A4-1 三员作用域的<strong>字符串协议</strong>，不是新枚举。 */
    public static final String PLATFORM = "PLATFORM";
    /** 本体 A4-1 三员作用域的字符串协议，不是新枚举。 */
    public static final String TENANT = "TENANT";

    private final String identityId;
    private final String userId;
    private final String username;
    private final String requesterDuty;
    private final String dutyScope;
    private final String requesterTenantId;

    private CallContext(String identityId, String userId, String username,
                        String requesterDuty, String dutyScope, String requesterTenantId) {
        this.identityId = Objects.requireNonNull(identityId, "identityId 不能为 null");
        this.userId = Objects.requireNonNull(userId, "userId 不能为 null");
        this.username = Objects.requireNonNull(username, "username 不能为 null");
        this.requesterDuty = Objects.requireNonNull(requesterDuty, "requesterDuty 不能为 null");
        this.dutyScope = Objects.requireNonNull(dutyScope, "dutyScope 不能为 null");
        this.requesterTenantId = Objects.requireNonNull(requesterTenantId, "requesterTenantId 不能为 null");
    }

    /**
     * 通用构造。六字段全部为字符串协议，<strong>刻意不做值域 / 跨字段一致性判定</strong>：
     * 那是 A1 / A15 / A17 的领域规则，唯一落点在各 domain 规约（见类注释「规约单点判定」）。
     * 身份三字段允许空串，仅用于 {@link #forSystemOperation(String, String)} 的无会话态场景。
     */
    public static CallContext of(String identityId, String userId, String username,
                                 String requesterDuty, String dutyScope, String requesterTenantId) {
        return new CallContext(identityId, userId, username,
                requesterDuty, dutyScope, requesterTenantId);
    }

    /**
     * 系统 / 定时 / 批量 / 事件重放 / Saga 补偿上下文：<strong>无会话态</strong>，
     * 身份字段沿用 V2.1 / V2.2 已登记的空串口径（A8 追溯由 infrastructure 从 trace 补齐）。
     *
     * <p>{@code dutyScope} 与 {@code requesterTenantId} 必须由 application <strong>显式指定</strong>
     * ——「这次操作在哪个作用域、针对哪个租户执行」是调用上下文的事实，不是领域规则判定；
     * 显式指定正是 C04 移交的 {@code ConfigChanged.tenantId} 错配风险的闭环手段，
     * 不得改成「取当前登录态」的隐式兜底。
     */
    public static CallContext forSystemOperation(String dutyScope, String requesterTenantId) {
        return of("", "", "", "", dutyScope, requesterTenantId);
    }

    /**
     * 是否无会话态上下文。<strong>技术判定</strong>（身份三字段同时为空串），不是本体公理；
     * 供 application 装配点与 Step 4 ACL 区分「是否需要 trace 补齐」，不参与 A1 / A15 / A17 判定。
     */
    public boolean isSystemTriggered() {
        return identityId.isEmpty() && userId.isEmpty() && username.isEmpty();
    }

    public String identityId() { return identityId; }
    public String userId() { return userId; }
    public String username() { return username; }
    public String requesterDuty() { return requesterDuty; }
    public String dutyScope() { return dutyScope; }
    public String requesterTenantId() { return requesterTenantId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CallContext c)) return false;
        return identityId.equals(c.identityId)
                && userId.equals(c.userId)
                && username.equals(c.username)
                && requesterDuty.equals(c.requesterDuty)
                && dutyScope.equals(c.dutyScope)
                && requesterTenantId.equals(c.requesterTenantId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(identityId, userId, username,
                requesterDuty, dutyScope, requesterTenantId);
    }

    @Override
    public String toString() {
        return "CallContext[" + requesterDuty + "@" + dutyScope
                + "/" + requesterTenantId + "]";
    }
}
