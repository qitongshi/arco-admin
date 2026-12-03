package com.ontology.admin.file.domain.repository;

import com.ontology.admin.common.domain.Repository;
import com.ontology.admin.file.domain.model.FileResource;
import com.ontology.admin.file.domain.model.shared.FileId;

import java.util.List;

/**
 * FileResource 仓储契约（建模 §6：findById / findByBiz / save）。
 *
 * 【无 delete / remove 方法】A12 只允许逻辑删除（{@code markDeleted()}），
 * 物理清理由 {@code FileDeleted} 事件在 Step 4 异步驱动；
 * 仓储契约不臆造物理删除能力，也不提供「恢复已删除文件」方法
 * （本体未定义恢复业务能力）。
 *
 * 【只存元数据】本仓储存取的是 FileResource 聚合，不含二进制流；
 * 对象存储的读写属 infrastructure 适配器，不在 domain 契约内。
 */
public final class FileRepositories {

    private FileRepositories() {}

    public interface FileResourceRepository extends Repository<FileResource, FileId> {

        /** 按业务模块列出；返回列表须为不可变快照 */
        List<FileResource> findByBiz(String bizModule);
    }
}
