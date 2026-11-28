package com.ontology.admin.dict.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.dict.domain.model.DictionaryType;
import com.ontology.admin.dict.domain.model.shared.DictCode;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * P1-6 分型规约：sys_member_status 与 sys_identity_status 必须是两个不同 dictType，
 * 且各自 itemValue 值域与 A11 双层状态机严格一致，不得互相借用值。
 *
 * 【V2.1 依据澄清】本规约引用 A11 是**正确的**（值域内容来自 A11 状态机）；
 * 「集合运行期不可变」由 A18 定义，落在 DictionaryType.assertValueDomainImmutable()。
 *
 * 【为什么比"code 不重复"更严】两个 code 不同但值域相同（例如都放 ACTIVE/LOCKED/DISABLED）
 * 依然构成混淆：自然人状态机没有 LOCKED（A11），前端下拉会凭空多出一个不存在的状态。
 * 因此本规约同时校验：① 两个 code 都存在且不同；② 各自值域精确匹配内置注册表；
 * ③ identity 字典不得出现 LOCKED；④ member 字典必须包含 LOCKED。
 */
public final class SystemStatusDictSeparationSpec {

    /** 校验单个系统状态字典的值域 */
    public void assertValueDomain(DictionaryType type) {
        if (type == null) {
            throw new DomainRuleViolation("P1-6", "系统状态字典不能为空");
        }
        String code = type.code().value();
        if (!SystemStatusDictCatalog.isSystemStatusCode(code)) {
            return;                                  // 普通字典不受本规约约束
        }
        if (!type.isBuiltIn()) {
            throw new DomainRuleViolation("A7",
                    "系统状态字典必须 builtIn=true（A7 内置保护）: " + code);
        }
        Set<String> actual = type.enabledItemValues();
        if (!SystemStatusDictCatalog.matchesRequiredValues(code, actual)) {
            throw new DomainRuleViolation("P1-6",
                    "系统状态字典值域与 A11 不一致: " + code
                            + " 期望=" + SystemStatusDictCatalog.requiredValuesOf(code)
                            + " 实际=" + actual);
        }
    }

    /** 校验一对系统状态字典：必须是两个不同 dictType，且值域不串味 */
    public void assertSeparated(DictionaryType memberType, DictionaryType identityType) {
        if (memberType == null || identityType == null) {
            throw new DomainRuleViolation("P1-6",
                    "成员状态字典与自然人状态字典必须同时存在且各自独立");
        }
        String memberCode = memberType.code().value();
        String identityCode = identityType.code().value();
        if (memberCode.equals(identityCode)) {
            throw new DomainRuleViolation("P1-6",
                    "成员状态与自然人状态不得使用同一 dictType: " + memberCode);
        }
        if (!DictCode.SYS_MEMBER_STATUS.equals(memberCode)
                || !DictCode.SYS_IDENTITY_STATUS.equals(identityCode)) {
            throw new DomainRuleViolation("P1-6",
                    "系统状态字典 code 命名错误（术语同源，禁止 sys_user_status 等残留）: "
                            + memberCode + " / " + identityCode);
        }
        if (memberType.id().value().equals(identityType.id().value())) {
            throw new DomainRuleViolation("P1-6",
                    "两个系统状态字典不得共用同一 dictTypeId");
        }
        assertValueDomain(memberType);
        assertValueDomain(identityType);
    }

    /** 系统初始化时校验全量字典：两个系统状态 code 必须齐备且唯一 */
    public void assertCatalogComplete(Collection<DictionaryType> allTypes) {
        Set<String> seen = new HashSet<>();
        for (DictionaryType t : allTypes) {
            String code = t.code().value();
            if (DictCode.SYSTEM_STATUS_CODES.contains(code) && !seen.add(code)) {
                throw new DomainRuleViolation("A9",
                        "系统状态字典 code 重复: " + code);
            }
        }
        if (!seen.containsAll(DictCode.SYSTEM_STATUS_CODES)) {
            throw new DomainRuleViolation("P1-6",
                    "系统初始化缺少内置状态字典: " + DictCode.SYSTEM_STATUS_CODES
                            + " 实际=" + seen);
        }
    }
}
