package com.ontology.admin.common.domain;

/**
 * 领域规则违反异常 → HTTP 语义的【统一映射表】（C10 / 方案 A：共享内核）。
 *
 * <p>【定性】本类属 application / interfaces 层的共享技术内核，不是本体概念：
 * 它不产生领域事件、不携带领域行为、不进事件总表，只是把 {@link DomainRuleViolation.axiom()}
 * 的公理编号翻译为 HTTP 状态码与稳定错误码，供 8 个上下文的 {@code @RestControllerAdvice}
 * 单点复用，杜绝「同一公理在不同服务返回不同状态码」的口径漂移。</p>
 *
 * <p>【权威】映射口径以本体公理为准，收敛于建模文档《02-DDD建模》§「异常 → HTTP 统一映射表」
 * 条款。C10 之前仅 auth-service 有 {@code ApiErrors.of()} 一份实现，其余 7 个上下文尚无
 * interfaces 层；本类上提该逻辑并补齐 C10 裁决：</p>
 * <ul>
 *   <li>401 — A2 凭证校验失败 / A14 会话失效（未认证或认证态过期）</li>
 *   <li>403 — A1 跨租户隔离 / A15 平台域 / A16 三权分立 / A17 审计独占（已认证但越权）</li>
 *   <li>409 — A11 状态机冲突 / A13 唯一性冲突 / A20 树结构冲突 / A21 Saga 生命周期冲突（资源状态冲突）</li>
 *   <li>400 — 其余（含 A18 字典值域固化 / A19 字典回流 / A5 / A6 / A7 / A8 / A9 / A10 / A12 / A22 / A23），参数或规则非法</li>
 * </ul>
 *
 * <p>【C10 变更点】A20（树形单父无环 / 有效停用节点不得挂新子）原落 default → 400，
 * 本裁决升 409，与 A11 / A13 同为「请求与当前资源状态冲突」语义；A21（租户生命周期与
 * Saga 完整性）同步升 409。A18 / A19 仍明确落 400（字典值域 / 回流属规则非法，非状态冲突）。
 * 异常码前缀 {@code DOMAIN_} 与公理编号载荷不变，仅 HTTP 状态码变化。</p>
 *
 * <p>【不新增异常码】本类不引入任何新编号，A1~A23 公理序列与 A24 空缺保持不变；
 * 未知公理一律落 default 400，保证未来新增公理在未裁决前有安全兜底。</p>
 */
public final class DomainErrorMapping {

    private DomainErrorMapping() {}

    /** 接口层错误载荷：状态码 + 稳定错误码 + 公理编号 + 面向调用方的消息 */
    public record HttpError(int status, String code, String axiom, String message)
            implements java.io.Serializable {
        private static final long serialVersionUID = 1L;
    }

    /**
     * 把领域异常翻译为统一 HTTP 错误。映射表唯一来源，业务代码不重复实现。
     */
    public static HttpError of(DomainRuleViolation e) {
        String axiom = e.axiom();
        return new HttpError(statusOf(axiom), "DOMAIN_" + axiom, axiom, e.getMessage());
    }

    /**
     * 公理编号 → HTTP 状态码。8 个上下文共用这一份 switch。
     */
    public static int statusOf(String axiom) {
        if (axiom == null) return 400;
        return switch (axiom) {
            case "A2", "A14" -> 401;
            case "A1", "A15", "A16", "A17" -> 403;
            case "A11", "A13", "A20", "A21" -> 409;
            default -> 400;
        };
    }
}
