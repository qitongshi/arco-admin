package com.ontology.admin.auth.infrastructure.tx;

import com.ontology.admin.auth.application.ApplicationPorts;

import java.util.function.Supplier;

/**
 * 本地事务适配器（Step 3 续：内存实现）。
 *
 * !!! 生产替换点 !!! Step 4 替换为 Spring TransactionTemplate：
 *   execute → template.execute(status -> work.get())
 * 且必须保证 UserIdentityRepository / UserRepository / OutboxPublisher
 * 共用同一个 Connection，否则"邀请入住同步强一致"会退化成两次提交。
 * 本实现在 work 抛异常时不计入 commits，用于冒烟测试验证回滚语义。
 */
public final class InMemoryTransactionRunner implements ApplicationPorts.TransactionRunner {

    private int commits;

    @Override
    public <T> T execute(Supplier<T> work) {
        T result = work.get();
        commits++;
        return result;
    }

    @Override
    public void run(Runnable work) {
        work.run();
        commits++;
    }

    public int commits() { return commits; }
}
