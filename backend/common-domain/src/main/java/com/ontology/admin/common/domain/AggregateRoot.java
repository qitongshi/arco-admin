package com.ontology.admin.common.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 聚合根基类。
 *
 * 本体约束：业务校验与状态流转必须封装在聚合内部，禁止外移到 Controller / Application Service。
 * 聚合根负责收集领域事件；application 层通过 pullDomainEvents() 取出后交给 Outbox 发布。
 */
public abstract class AggregateRoot<ID extends EntityId> {

    private final ID id;
    private long version = 0L;

    private final List<DomainEvent> pendingEvents = new ArrayList<>();

    protected AggregateRoot(ID id) {
        this.id = Objects.requireNonNull(id, "聚合根 ID 不能为空");
    }

    public final ID id() {
        return id;
    }

    public final long version() {
        return version;
    }

    /** 由 infrastructure 的仓储在加载聚合时回填版本号 */
    public final void restoreVersion(long version) {
        this.version = version;
    }

    protected final void bumpVersion() {
        this.version++;
    }

    /** 聚合内业务方法调用，注册领域事实 */
    protected final void registerEvent(DomainEvent event) {
        pendingEvents.add(Objects.requireNonNull(event, "领域事件不能为空"));
        bumpVersion();
    }

    /** application 层在事务提交前取出（一次性），交 OutboxPublisher */
    public final List<DomainEvent> pullDomainEvents() {
        if (pendingEvents.isEmpty()) {
            return Collections.emptyList();
        }
        List<DomainEvent> snapshot = List.copyOf(pendingEvents);
        pendingEvents.clear();
        return snapshot;
    }

    /** 供测试与审计查看未发布事件，不移除 */
    public final List<DomainEvent> peekDomainEvents() {
        return List.copyOf(pendingEvents);
    }
}
