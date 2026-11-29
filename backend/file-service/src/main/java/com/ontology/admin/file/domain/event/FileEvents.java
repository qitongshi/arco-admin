package com.ontology.admin.file.domain.event;

import com.ontology.admin.common.domain.DomainEvent;

import java.time.Instant;
import java.util.Map;

/**
 * File 上下文领域事件（建模 §6 / 事件总表第 11 组）：FileUploaded、FileDeleted 两类。
 *
 * 事件语义在 domain；eventId / traceId / Outbox / RocketMQ SDK 在 infrastructure。
 * 订阅方：存储清理（FileDeleted）、Audit（两类）。
 *
 * 【tenantId 口径】本体 FileResource 本身就有 tenantId 属性，事件直接取聚合值，
 * 不使用空串；平台域文件按 A4-2 取 "PLATFORM" 哨兵。
 *
 * 【载荷只含本体元数据，不含二进制内容】A12「只存元数据」在事件层的延伸。
 * 特别的：{@link FileDeleted} 必须携带 storageKey 的 bucket / objectKey，
 * 否则「逻辑删除 + 异步物理清理」的订阅方无从定位对象——这是事件契约的必要字段，
 * 不是敏感信息。
 *
 * 【已知约束】本体 FileResource 无操作人身份 / 三员属性，
 * 故 identityId / dutyScope 恒空串；A8 所需操作人上下文由 infrastructure
 * 从 trace 补齐（Step 4 落地，与 config / dict 上下文同款口径）。
 */
public final class FileEvents {

    private FileEvents() {}

    public record FileUploaded(
            String fileId,
            String tenantId,
            String fileName,
            String mimeType,
            long fileSize,
            String bizModule,
            String uploadedBy,
            Instant occurredAt) implements DomainEvent {

        @Override public String eventType() { return "FileUploaded"; }
        @Override public String aggregateType() { return "FileResource"; }
        @Override public String aggregateId() { return fileId; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of(
                    "fileId", fileId,
                    "fileName", fileName,
                    "mimeType", mimeType,
                    "fileSize", fileSize,
                    "bizModule", bizModule,
                    "uploadedBy", uploadedBy);
        }
    }

    public record FileDeleted(
            String fileId,
            String tenantId,
            String bucket,
            String objectKey,
            Instant occurredAt) implements DomainEvent {

        @Override public String eventType() { return "FileDeleted"; }
        @Override public String aggregateType() { return "FileResource"; }
        @Override public String aggregateId() { return fileId; }
        @Override public String identityId() { return ""; }
        @Override public String dutyScope() { return ""; }
        @Override public Map<String, Object> payload() {
            return Map.of(
                    "fileId", fileId,
                    "bucket", bucket,
                    "objectKey", objectKey);
        }
    }
}
