package com.ontology.admin.dict.domain.repository;

import com.ontology.admin.common.domain.Repository;
import com.ontology.admin.dict.domain.model.DictionaryType;
import com.ontology.admin.dict.domain.model.shared.DictCode;
import com.ontology.admin.dict.domain.model.shared.DictTypeId;

import java.util.List;
import java.util.Optional;

/**
 * DictionaryType 仓储契约（建模文档 §5：findByCode / findAllWithItems / save）。
 *
 * 【组合边界】只有类型级仓储，不提供 DictionaryItem 级 find/save ——
 * 项必须随聚合整体加载与保存，禁止脱离类型直接操作（本体 1:N 组合）。
 * 【平台级全局】无 tenantId 过滤条件，字典对所有上下文开放（A9）。
 */
public final class DictRepositories {

    private DictRepositories() {}

    public interface DictionaryTypeRepository extends Repository<DictionaryType, DictTypeId> {

        Optional<DictionaryType> findByCode(DictCode code);

        /** 全量拉取（含所有 item），供 OHS 全量/增量接口与前端字典缓存初始化 */
        List<DictionaryType> findAllWithItems();

        boolean existsByCode(DictCode code);
    }
}
