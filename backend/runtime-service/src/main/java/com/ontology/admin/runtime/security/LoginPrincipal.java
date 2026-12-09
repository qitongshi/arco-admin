/**
 * Spring Security 主体：只携带领域登录结果的只读投影。
 *
 * <p>不含 permKeys、不含口令哈希；权限始终以服务端 SessionState 为权威来源，
 * 主体只用于定位当前会话与展示基本信息。</p>
 */
package com.ontology.admin.runtime.security;

import java.util.List;

public record LoginPrincipal(
        String token,
        String sessionId,
        String identityId,
        String userId,
        String account,
        String activeDuty,
        List<String> availableDuties
) {}
