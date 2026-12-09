/**
 * 领域认证令牌：把「账号 + 明文口令」交给 Spring Security 的 AuthenticationManager，
 * 由 AuthenticationProvider 转调领域登录用例完成判定。
 */
package com.ontology.admin.runtime.security;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Collection;
import java.util.List;

public final class DomainAuthenticationToken extends UsernamePasswordAuthenticationToken {

    public DomainAuthenticationToken(Object principal, Object credentials) {
        super(principal, credentials);
    }

    public DomainAuthenticationToken(Object principal, Object credentials,
                                     Collection<? extends GrantedAuthority> authorities) {
        super(principal, credentials, authorities);
    }

    /** 认证成功后返回已认证令牌，主体换成 LoginPrincipal，凭证立即清空 */
    public static DomainAuthenticationToken authenticated(LoginPrincipal principal) {
        return new DomainAuthenticationToken(principal, null,
                List.of(new SimpleGrantedAuthority("ROLE_USER")));
    }
}
