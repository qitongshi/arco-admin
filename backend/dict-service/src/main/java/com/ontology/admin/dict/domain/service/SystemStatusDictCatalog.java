package com.ontology.admin.dict.domain.service;

import com.ontology.admin.dict.domain.model.shared.DictCode;

import java.util.Map;
import java.util.Set;

/**
 * SystemStatusDictCatalog —— 系统状态字典的内置值域（不可变值对象/注册表）。
 *
 * 【为什么需要它】P1-6 只要求「sys_member_status 与 sys_identity_status 是两个不同 dictType」，
 * 但仅检查 code 不重复防不住真正的混淆：A11 双层状态机的值域本就不同——
 *  - User（系统用户）：ACTIVE / LOCKED / DISABLED，允许 ACTIVE→LOCKED→ACTIVE 超时自动解锁；
 *  - UserIdentity（自然人）：ACTIVE / DISABLED，**没有 LOCKED**。
 * 若把 LOCKED 塞进 identity 字典，或让两个 code 指向同一批 itemValue，
 * 就会在前端下拉里出现「自然人被锁定」这种本体不存在的状态，属于语义污染。
 *
 * 【本体依据】A11（状态机取值集）+ A18（集合固化，V2.1 新增）
 *            + 本体 §3 dictTypeCode 定义 + 建模文档 §5 P1-6 修复。
 * 【分工】A11 定义集合内容，A18 定义集合不可变，二者不互相替代。
 * 【不可变】静态 final Map + Set.copyOf，运行时不开放任何修改接口（同 DutySeparationMatrix 口径）。
 */
public final class SystemStatusDictCatalog {

    private SystemStatusDictCatalog() {}

    /** 成员状态值域（User.status，本体 §3 / A11） */
    public static final Set<String> MEMBER_STATUS_VALUES =
            Set.of("ACTIVE", "LOCKED", "DISABLED");

    /** 自然人状态值域（UserIdentity.identityStatus，本体 §3 / A11） */
    public static final Set<String> IDENTITY_STATUS_VALUES =
            Set.of("ACTIVE", "DISABLED");

    /** code → 该字典允许且必须完整包含的 itemValue 集合 */
    public static final Map<String, Set<String>> REQUIRED_VALUES = Map.of(
            DictCode.SYS_MEMBER_STATUS, MEMBER_STATUS_VALUES,
            DictCode.SYS_IDENTITY_STATUS, IDENTITY_STATUS_VALUES);

    public static boolean isSystemStatusCode(String code) {
        return REQUIRED_VALUES.containsKey(code);
    }

    public static Set<String> requiredValuesOf(String code) {
        return REQUIRED_VALUES.get(code);
    }

    /** 系统状态字典必须恰好完整包含规定值域，少一个或多一个都判为混淆/污染 */
    public static boolean matchesRequiredValues(String code, Set<String> actualValues) {
        Set<String> required = REQUIRED_VALUES.get(code);
        return required != null && actualValues != null && required.equals(actualValues);
    }
}
