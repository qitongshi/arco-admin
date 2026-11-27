package com.ontology.admin.auth.infrastructure.outbox;

import com.ontology.admin.common.domain.DomainEvent;
import com.ontology.admin.common.domain.OutboxPublisher;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * 事务性发件箱适配器（Step 3 续：内存实现）。
 *
 * !!! 生产替换点 !!! Step 4 替换为 outbox_event 表写入 + RocketMQ 投递器：
 *  - 写入与聚合变更在同一本地事务（本类在 infra 层，但由 application 在同一个
 *    TransactionRunner 内调用，因此共享事务边界）；
 *  - 投递信封（eventId / traceId / 序列化 / topic / tag）在 infrastructure 组装，
 *    domain 的 DomainEvent 只留业务语义；
 *  - 消费端以 eventId 幂等去重。
 */
public final class InMemoryOutbox implements OutboxPublisher {

    private final List<DomainEvent> events = new ArrayList<>();

    @Override
    public void enqueue(Collection<DomainEvent> batch) {
        for (DomainEvent e : batch) {
            events.add(Objects.requireNonNull(e, "发件箱事件不能为空"));
        }
    }

    public List<DomainEvent> published() { return List.copyOf(events); }

    public long countOf(String eventType) {
        return events.stream().filter(e -> e.eventType().equals(eventType)).count();
    }

    public boolean exists(String eventType) { return countOf(eventType) > 0; }

    public void clear() { events.clear(); }
}
