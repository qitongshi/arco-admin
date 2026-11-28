package com.ontology.admin.dict.domain.model.shared;

import com.ontology.admin.common.domain.EntityId;

/** 字典项 ID（聚合内实体标识，不是聚合根）。 */
public final class DictItemId extends EntityId {
    public DictItemId(String value) { super(value); }
}
