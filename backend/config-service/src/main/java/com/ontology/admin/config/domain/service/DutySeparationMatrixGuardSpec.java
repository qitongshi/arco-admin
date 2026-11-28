package com.ontology.admin.config.domain.service;

import com.ontology.admin.common.domain.DomainRuleViolation;
import com.ontology.admin.common.domain.Specification;
import com.ontology.admin.config.domain.model.shared.ConfigKey;

import java.util.Locale;

/**
 * DutySeparationMatrixGuardSpec ——【A16 + 建模 §8 不变量】
 * 「DutySeparationMatrix 不落在 SystemConfig 里（避免变成可运行时修改的配置），
 *   固化为不可变值对象」。
 *
 * 本规约是**本体禁令**，不是部署参数：判据直接取自本体术语表的 Class 名
 * `DutySeparationMatrix`，因此可以在 domain 固化；它不受
 * ConfigKeyCatalogSpec 策略影响（即使目录放行也必须拒绝）。
 *
 * 采用「归一化术语包含」判定（去掉非字母数字后小写匹配），
 * 使 `duty.separation.matrix` / `DUTY_SEPARATION_MATRIX` / `dutySeparationMatrix`
 * 等命名风格一律被拦截——禁令宁可误拒，不可漏放。
 */
public final class DutySeparationMatrixGuardSpec implements Specification<ConfigKey> {

    /** 本体 Class 名 DutySeparationMatrix 的归一化形式 */
    private static final String ONTOLOGY_TERM = "dutyseparationmatrix";

    @Override
    public boolean isSatisfiedBy(ConfigKey candidate) {
        return candidate != null && !normalize(candidate.value()).contains(ONTOLOGY_TERM);
    }

    public void assertNotMatrix(ConfigKey key) {
        if (!isSatisfiedBy(key)) {
            throw new DomainRuleViolation("A16",
                    "职责分离矩阵是不可变值对象，禁止作为 SystemConfig 配置项运行期修改: "
                            + key.value());
        }
    }

    private static String normalize(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')) {
                sb.append(c);
            }
        }
        return sb.toString().toLowerCase(Locale.ROOT);
    }
}
