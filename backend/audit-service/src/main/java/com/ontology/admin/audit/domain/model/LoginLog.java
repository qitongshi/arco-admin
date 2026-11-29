package com.ontology.admin.audit.domain.model;

import com.ontology.admin.audit.domain.model.shared.LogId;
import com.ontology.admin.audit.domain.service.SanitizationSpec;
import com.ontology.admin.common.domain.AggregateRoot;
import com.ontology.admin.common.domain.DomainRuleViolation;

import java.time.Instant;
import java.util.Objects;

/**
 * LoginLog 聚合根（本体 §3 / 建模 §7，append-only）。
 *
 * 【属性严格同源本体 §3】logId（基类）、identityId、userId、username、tenantId、
 * activeDuty【V2.0 补】、loginType、ip / userAgent / location、resultStatus、occurredAt。
 *
 * 承载公理 / 不变量：
 *  - A8：append-only；ip / userAgent 等敏感字段写入前脱敏；
 *  - 建模 §7 不变量：**登录日志同时记录 identityId + userId + activeDuty**
 *    （三者均 requireText，缺一不可 —— 这是 A16 收紧到 identityId 后审计可追溯的前提）；
 *  - A14：activeDuty 是会话态三员履职身份，以字符串协议记录，不 import 其它上下文类型。
 *
 * 【脱敏同样是结构性保证】工厂只接受原始 ip / userAgent / location + SanitizationSpec，
 * 内部逐字段 apply，聚合持有的是脱敏值；location 是否敏感由策略决定，domain 不自行假设。
 *
 * 【裁决 4=A】全程不 registerEvent，与 OperationLog 同款。
 */
public final class LoginLog extends AggregateRoot<LogId> {

    private final String identityId;
    private final String userId;
    private final String username;
    private final String tenantId;
    private final String activeDuty;
    private final String loginType;
    private final String ip;
    private final String userAgent;
    private final String location;
    private final String resultStatus;
    private final Instant occurredAt;

    private LoginLog(LogId id, String identityId, String userId, String username,
                     String tenantId, String activeDuty, String loginType,
                     String ip, String userAgent, String location,
                     String resultStatus, Instant occurredAt) {
        super(id);
        this.identityId = requireText(identityId, "identityId", "A8");
        this.userId = requireText(userId, "userId", "A8");
        this.username = requireText(username, "username", "A8");
        this.tenantId = requireText(tenantId, "tenantId", "A1");
        this.activeDuty = requireText(activeDuty, "activeDuty", "A8");
        this.loginType = requireText(loginType, "loginType", "A8");
        this.ip = Objects.requireNonNull(ip, "ip 不能为空");
        this.userAgent = Objects.requireNonNull(userAgent, "userAgent 不能为空");
        this.location = Objects.requireNonNull(location, "location 不能为空");
        this.resultStatus = requireText(resultStatus, "resultStatus", "A8");
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt 不能为空");
    }

    /**
     * 登记一条登录日志。ip / userAgent / location 按注入策略脱敏后才进入聚合。
     * 不产生任何领域事件（append-only 终止型记录）。
     */
    public static LoginLog create(
            LogId id, String identityId, String userId, String username, String tenantId,
            String activeDuty, String loginType,
            String rawIp, String rawUserAgent, String rawLocation,
            String resultStatus, SanitizationSpec spec, Instant occurredAt) {
        Objects.requireNonNull(id, "logId 不能为空");
        Objects.requireNonNull(spec, "SanitizationSpec 不能为空");
        return new LoginLog(id, identityId, userId, username, tenantId, activeDuty, loginType,
                spec.apply("ip", rawIp),
                spec.apply("userAgent", rawUserAgent),
                spec.apply("location", rawLocation),
                resultStatus, occurredAt);
    }

    /** infrastructure 从持久化重建只读投影；重建不是业务事实，不发事件 */
    public static LoginLog restore(
            LogId id, String identityId, String userId, String username, String tenantId,
            String activeDuty, String loginType, String ip, String userAgent, String location,
            String resultStatus, Instant occurredAt, long version) {
        LoginLog log = new LoginLog(id, identityId, userId, username, tenantId, activeDuty,
                loginType, ip, userAgent, location, resultStatus, occurredAt);
        log.restoreVersion(version);
        return log;
    }

    private static String requireText(String raw, String name, String axiom) {
        Objects.requireNonNull(raw, name + " 不能为空");
        if (raw.isBlank()) {
            throw new DomainRuleViolation(axiom, name + " 不能为空白");
        }
        return raw;
    }

    // ---------- 只读访问 ----------

    public String identityId() { return identityId; }
    public String userId() { return userId; }
    public String username() { return username; }
    public String tenantId() { return tenantId; }
    public String activeDuty() { return activeDuty; }
    public String loginType() { return loginType; }
    public String ip() { return ip; }
    public String userAgent() { return userAgent; }
    public String location() { return location; }
    public String resultStatus() { return resultStatus; }
    public Instant occurredAt() { return occurredAt; }
}
