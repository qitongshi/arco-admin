package com.ontology.admin.common.domain;

import java.util.Collection;

/**
 * 事务性发件箱端口（domain/application 层定义，infrastructure 实现）。
 *
 * 落地约定：聚合根 pullDomainEvents() → 本端口在【同一个本地事务】内写入 outbox 表
 * → 提交后由投递器异步发 RocketMQ。避免"事务提交了、事件没发出去"。
 */
public interface OutboxPublisher {

    void enqueue(Collection<DomainEvent> events);
}
