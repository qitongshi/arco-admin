package com.ontology.admin.dict.domain.service;

import com.ontology.admin.dict.domain.model.shared.DictCode;

/**
 * Dictionary 上下文 ACL 端口（接口在 domain，实现全部在 infrastructure）。
 * 与其他上下文的 Ports 完全独立，跨上下文一律走字符串协议。
 */
public final class Ports {

    private Ports() {}

    /**
     * A9 引用检查 ——【单一路径，消除 P2-6「或」字歧义】
     * 审计报告曾指出 V1.1 写「事件快照或开放接口 ACL」，两路并存会导致判定不一致；
     * 建模文档 V2.0 §5 已裁决为**统一走开放接口 ACL**。
     * Step 4 由各业务上下文暴露 isReferenced(code, value) 的 OHS 接口，
     * 字典上下文通过 Feign 聚合查询，不维护第二套事件快照。
     */
    public interface DictItemReferencePort {
        boolean isReferenced(DictCode dictTypeCode, String itemValue);
    }

    /** A9 / A13：dictTypeCode 平台级全局唯一（DB 唯一索引兜底） */
    public interface DictCodeUniquePort {
        boolean exists(DictCode dictTypeCode);
    }
}
