package com.ontology.admin.common.domain;

/**
 * ID 生成端口。实现在 infrastructure 层（雪花算法），domain 层不依赖任何具体算法。
 */
public interface IdGenerator {

    String nextId();

    /** 事件 ID，与聚合 ID 同源但独立序列，用于消费端幂等去重 */
    String nextEventId();
}
