/**
 * Step 4 运行时装配入口。
 *
 * <p>只扫描 com.ontology.admin.runtime 包：八个上下文的 domain 层是零框架纯 Java，
 * 不注册为 Spring Bean；本模块按 C14「只读查询投影与查询仓储（读写分离，domain 不含查询契约）」
 * 提供独立的 interfaces 适配，domain 源码零改动。</p>
 *
 * <p>生产按 C18 / C19 替换为 MyBatis-Plus 仓储、Redis 会话、Feign ACL、RocketMQ Outbox、
 * Nacos / Sentinel / Seata / Gateway 后，本模块只换 infrastructure 适配器，DTO 契约不变。</p>
 */
package com.ontology.admin.runtime;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "com.ontology.admin.runtime")
public class AdminRuntimeApplication {

    public static void main(String[] args) {
        SpringApplication.run(AdminRuntimeApplication.class, args);
    }
}
