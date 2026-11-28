package com.ontology.admin.dict.domain.model.shared;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.ValueObject;

import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * DictCode —— 字典类型编码（本体 DictionaryType.dictTypeCode）。
 *
 * 【P1-6 修复 / 术语同源】成员状态与自然人是两套独立状态机（A11），
 * 历史上曾残留 sys_user_status 一词，V2.0 统一为：
 *  - {@link #SYS_MEMBER_STATUS}  = sys_member_status   （User / 租户成员）
 *  - {@link #SYS_IDENTITY_STATUS} = sys_identity_status （UserIdentity / 自然人）
 * 两者不得混淆、不得合并为同一 dictType（由 SystemStatusDictSeparationSpec 强制）。
 *
 * 【A9】平台级全局唯一（无 tenantId 维度），编码格式固定小写下划线，便于前端按 code 拉字典。
 */
public final class DictCode implements ValueObject {

    public static final String SYS_MEMBER_STATUS = "sys_member_status";
    public static final String SYS_IDENTITY_STATUS = "sys_identity_status";

    /** 系统状态字典：这两个 code 是内置保留码，必须各自独立存在 */
    public static final Set<String> SYSTEM_STATUS_CODES = Set.of(
            SYS_MEMBER_STATUS, SYS_IDENTITY_STATUS);

    private static final Pattern PATTERN = Pattern.compile("[a-z][a-z0-9_]{1,63}");

    private final String value;

    public DictCode(String value) {
        Objects.requireNonNull(value, "dictTypeCode 不能为空");
        if (!PATTERN.matcher(value).matches()) {
            throw new DomainRuleViolation("A9",
                    "dictTypeCode 格式非法（须小写字母开头、仅含小写/数字/下划线、2~64 位）: " + value);
        }
        this.value = value;
    }

    public static DictCode memberStatus() { return new DictCode(SYS_MEMBER_STATUS); }
    public static DictCode identityStatus() { return new DictCode(SYS_IDENTITY_STATUS); }

    public boolean isSystemStatusCode() {
        return SYSTEM_STATUS_CODES.contains(value);
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof DictCode c && value.equals(c.value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }

    @Override
    public String toString() {
        return value;
    }
}
