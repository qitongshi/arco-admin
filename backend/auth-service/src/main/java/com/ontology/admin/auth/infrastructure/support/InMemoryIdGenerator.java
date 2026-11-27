package com.ontology.admin.auth.infrastructure.support;

import com.ontology.admin.common.domain.IdGenerator;

import java.util.concurrent.atomic.AtomicLong;

/**
 * ID 生成适配器（Step 3 续：内存实现）。
 * Step 4 替换为雪花算法 / 美团 Leaf，端口 IdGenerator 不变。
 */
public final class InMemoryIdGenerator implements IdGenerator {

    private final AtomicLong seq = new AtomicLong();
    private final String prefix;

    public InMemoryIdGenerator() { this("ID"); }

    public InMemoryIdGenerator(String prefix) { this.prefix = prefix; }

    @Override public String nextId() { return prefix + "-" + seq.incrementAndGet(); }

    @Override public String nextEventId() { return "EVT-" + seq.incrementAndGet(); }
}
