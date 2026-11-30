package com.ontology.admin.file.domain.repository;

import com.ontology.admin.common.domain.Repository;
import com.ontology.admin.file.domain.model.FileResource;
import com.ontology.admin.file.domain.model.shared.FileId;

import java.util.List;

/**
 * FileResource 仓储契约（建模 §6：findById / findByTenantAndBiz / save）。
 *
 * 【A15 过滤义务】infrastructure 实现 {@code findByTenantAndBiz} 时，
 * 若查询方为 PLATFORM 域，**不得**把真实租户文件带出（哨兵域过滤）；
 * 真实租户查询也不得带出 PLATFORM 域或其它租户的文件（A1 隔离）。
 * 过滤条件属存储映射细节，不进领域层，但契约义务在此写死。
 *
 * 【无 delete / remove 方法】A12 只允许逻辑删除（{@code markDeleted()}），
 * 物理清理由 {@code FileDeleted} 事件在 Step 4 异步驱动；
 * 仓储契约不臆造物理删除能力，也不提供「恢复已删除文件」方法
 * （本体未定义恢复业务能力）。
 *
 * 【只存元数据】本仓储存取的是 FileResource 聚合，不含二进制流；
 * 对象存储的读写属 infrastructure 适配器，不在 domain 契约内。
 *
 * 【C09 / 方案 A · A1 兜底落地层】上方 A15 过滤义务即 A1 硬隔离的落地要求：
 * 跨真实租户隔离的硬兜底落在本仓储 infrastructure 查询实现，而非 ACL 适配器或网关。
 * {@code findByTenantAndBiz} 的查询条件必须由统一基类 / 模板强制注入「租户谓词」
 * （按给定 tenantId 过滤、PLATFORM 哨兵域不得带出真实租户文件），业务代码无法省略，
 * 禁止提供绕过 tenantId 的裸查询入口。domain 签名不变；「哪个真实租户」由查询层兜底。
 * 详见建模文档 §「跨真实租户 A1 兜底落地层」条款与台账 C09。
 */
public final class FileRepositories {

    private FileRepositories() {}

    public interface FileResourceRepository extends Repository<FileResource, FileId> {

        /** 按租户 + 业务模块列出；返回列表须为不可变快照，且已应用 A1/A15 过滤 */
        List<FileResource> findByTenantAndBiz(String tenantId, String bizModule);
    }
}
