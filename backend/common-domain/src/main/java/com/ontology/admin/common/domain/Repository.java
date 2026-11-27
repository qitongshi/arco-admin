package com.ontology.admin.common.domain;

import java.util.Optional;

/**
 * 仓储契约（domain 层只定义接口，实现在 infrastructure 层）。
 * 注意：这不是 DAO，也不映射数据库表；它按聚合边界存取完整聚合。
 */
public interface Repository<T extends AggregateRoot<ID>, ID extends EntityId> {

    Optional<T> findById(ID id);

    T save(T aggregate);
}
