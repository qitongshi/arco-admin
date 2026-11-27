package com.ontology.admin.common.domain;

import java.time.Instant;
import java.util.Map;

/**
 * 领域事件语义接口（domain 层）。
 *
 * 分层约定（建模文档 V2.0 §第一部分4）：
 *  - 本接口及具体事件类在 domain 层，只定义业务语义字段；
 *  - eventId / traceId / 序列化 / Outbox 投递 / RocketMQ SDK 全部在 infrastructure 层；
 *  - application 层在事务提交后统一发布，不写业务规则。
 *
 * 事件信封的技术字段由 infrastructure 的 DomainEventEnvelope 包装，不污染领域层。
 */
public interface DomainEvent {

    /** 事件类型名，如 MemberJoined */
    String eventType();

    /** 产生事件的聚合类型，如 User */
    String aggregateType();

    /** 产生事件的聚合 ID */
    String aggregateId();

    /** 真实租户ID / PLATFORM / 空（平台级事件） */
    String tenantId();

    /** 身份相关事件必填 */
    String identityId();

    /** 三员相关事件必填：PLATFORM / TENANT */
    String dutyScope();

    Instant occurredAt();

    /** 事件业务载荷（只含本体属性，不含 passwordHash 等私密字段） */
    Map<String, Object> payload();
}
