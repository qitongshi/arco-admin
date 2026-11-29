package com.ontology.admin.file.domain.model.shared;

import com.ontology.admin.common.domain.EntityId;

/**
 * FileId —— 文件资源标识（本体 FileResource.fileId）。
 *
 * 术语同源：命名直接取本体属性 fileId，不与其它上下文的 ID 混用。
 * 继承 {@link EntityId} 获得不可变、非空、按值相等语义。
 */
public final class FileId extends EntityId {

    public FileId(String value) {
        super(value);
    }
}
