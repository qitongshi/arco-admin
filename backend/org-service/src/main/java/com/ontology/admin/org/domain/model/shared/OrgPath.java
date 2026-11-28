package com.ontology.admin.org.domain.model.shared;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.ValueObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * OrgPath —— 物化路径值对象（本体 §3 / **A20 物化路径完整性** / 建模文档 §4，达梦兼容见本体第二部分4）。
 *
 * 【公理归属 V2.3】路径格式、段合法性、rebase 前缀一致性、子树 LIKE 转义均属 A20；
 * A20 不覆盖跨租户（A1）、平台域（A15）、禁删（A7）与数据权限展开（A6）。
 *
 * 格式 {@code /1/5/12/}：以 '/' 开头、以 '/' 结尾，段间用 '/' 分隔，段 = orgId。
 * 【不可变】所有变更返回新实例；禁止 setter。
 *
 * 三件事全部收在本类内，不外泄到 SQL：
 *  1. 防环：{@link #contains(OrgPath)} 用前缀判定「other 是否落在本节点子树内」，O(1)；
 *  2. 子树重算：{@link #rebase(OrgPath, OrgPath)} 把旧父前缀换成新父前缀，整棵子树一次算完；
 *  3. 子树查询：{@link #subtreeLikePrefix()} 产出 {@code /1/5/%}，
 *     MySQL / 达梦统一走 LIKE，禁用 MySQL 专有路径函数（本体达梦兼容策略）。
 */
public final class OrgPath implements ValueObject {

    private final String value;

    public OrgPath(String value) {
        Objects.requireNonNull(value, "orgPath 不能为空");
        if (value.length() < 3 || value.charAt(0) != '/' || value.charAt(value.length() - 1) != '/') {
            throw new DomainRuleViolation("A20",
                    "orgPath 必须以 '/' 开头且以 '/' 结尾: " + value);
        }
        // 逐段校验：段非空、不含首尾空白、不含 '/'
        // 【刻意不禁止 '_' / '%'】本体 A4-2 的 PLATFORM_ORG 哨兵含下划线；
        // LIKE 通配符风险由 subtreeLikePrefix() + LIKE_ESCAPE_CHAR 在输出侧转义解决，
        // 而不是限制业务 ID 字符集（限制字符集会与本体冲突且挡不住历史数据）。
        String inner = value.substring(1, value.length() - 1);
        for (String seg : inner.split("/", -1)) {
            if (seg.isEmpty() || seg.isBlank() || seg.trim().length() != seg.length()) {
                throw new DomainRuleViolation("A20",
                        "orgPath 段非法（空/空白/首尾空白）: " + value);
            }
        }
        this.value = value;
    }

    /** 根组织路径：/{orgId}/ */
    public static OrgPath root(OrgId orgId) {
        return new OrgPath("/" + Objects.requireNonNull(orgId, "orgId 不能为空").value() + "/");
    }

    /** 挂载子节点：父路径 + 子 orgId + '/' */
    public OrgPath child(OrgId childId) {
        return new OrgPath(value + Objects.requireNonNull(childId, "childId 不能为空").value() + "/");
    }

    /** 是否为根（只有一段） */
    public boolean isRoot() {
        return depth() == 1;
    }

    /** 路径段数 */
    public int depth() {
        return segments().size();
    }

    /** 路径段列表（去掉首尾斜杠） */
    public List<String> segments() {
        List<String> result = new ArrayList<>();
        for (String seg : value.substring(1, value.length() - 1).split("/")) {
            result.add(seg);
        }
        return List.copyOf(result);
    }

    /** 根组织 ID = 第一个路径段（OrgCreated.rootOrgId 的来源） */
    public String rootOrgId() {
        return segments().get(0);
    }

    /** 直接父路径；根节点返回 null */
    public OrgPath parentPath() {
        if (isRoot()) {
            return null;
        }
        int lastSlash = value.lastIndexOf('/', value.length() - 2);
        return new OrgPath(value.substring(0, lastSlash + 1));
    }

    /**
     * 防环与子树判定：other 是否落在本节点子树内（含自身）。
     * 前缀判定必须带尾斜杠，避免 '/1/5/' 误匹配 '/1/50/'。
     */
    public boolean contains(OrgPath other) {
        Objects.requireNonNull(other, "other 不能为空");
        return other.value.startsWith(value);
    }

    /** 严格后代（不含自身） */
    public boolean isStrictDescendantOf(OrgPath ancestor) {
        return !value.equals(ancestor.value) && value.startsWith(ancestor.value);
    }

    /**
     * 子树重算：把以 oldParentPath 为前缀的整段路径，平移到 newParentPath 之下。
     * 例：本路径 /1/5/12/，旧父 /1/，新父 /9/ → /9/5/12/。
     * 由 OrgTreeService 对本节点与其所有后代统一调用，保证单事务内路径一致。
     */
    public OrgPath rebase(OrgPath oldParentPath, OrgPath newParentPath) {
        Objects.requireNonNull(oldParentPath, "oldParentPath 不能为空");
        Objects.requireNonNull(newParentPath, "newParentPath 不能为空");
        if (!value.startsWith(oldParentPath.value)) {
            throw new DomainRuleViolation("A20",
                    "orgPath 不以给定旧父路径为前缀，无法 rebase: " + value
                            + " oldParent=" + oldParentPath.value);
        }
        return new OrgPath(newParentPath.value + value.substring(oldParentPath.value.length()));
    }

    /**
     * LIKE 转义字符（达梦 / MySQL 均支持 {@code LIKE ? ESCAPE '\'}）。
     * infrastructure 生成子树查询时必须带上 ESCAPE 子句，否则转义不生效。
     */
    public static final char LIKE_ESCAPE_CHAR = '\\';

    /**
     * 子树查询前缀：/1/5/ → /1/5/%。
     *
     * 【A4-2 哨兵兼容】路径段中的 '\' / '%' / '_' 先转义再拼 '%'：
     * 例如 /PLATFORM_ORG/ → /PLATFORM\_ORG/%，避免 '_' 被 LIKE 当单字符通配，
     * 造成 /PLATFORMXORG/ 之类路径被误纳入子树（跨组织越权）。
     * 调用方 SQL 必须为 {@code LIKE ? ESCAPE '\'}。
     */
    public String subtreeLikePrefix() {
        StringBuilder sb = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' || c == '%' || c == '_') {
                sb.append(LIKE_ESCAPE_CHAR);
            }
            sb.append(c);
        }
        return sb.append('%').toString();
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof OrgPath p && value.equals(p.value);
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
