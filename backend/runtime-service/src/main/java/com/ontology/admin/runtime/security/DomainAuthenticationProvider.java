/**
 * 认证提供者：Spring Security 唯一的认证入口，业务判定全部委托给领域登录用例。
 *
 * <p>不做「查库比对密码」「判断账号是否存在」这类领域规则；失败信息统一收敛为
 * 「凭证无效或账号不存在」，避免通过错误差异枚举账号。</p>
 */
package com.ontology.admin.runtime.security;

import com.ontology.admin.auth.interfaces.ApiException;
import com.ontology.admin.auth.interfaces.AuthApi;
import com.ontology.admin.auth.interfaces.AuthDtos;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class DomainAuthenticationProvider implements AuthenticationProvider {

    private final AuthApi authApi;

    public DomainAuthenticationProvider(AuthApi authApi) {
        this.authApi = Objects.requireNonNull(authApi);
    }

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        String account = authentication.getName() == null ? "" : authentication.getName().trim();
        String rawPassword = authentication.getCredentials() == null
                ? "" : String.valueOf(authentication.getCredentials());

        try {
            AuthDtos.LoginResponse result = authApi.login(new AuthDtos.LoginRequest(
                    account, rawPassword, null, "PASSWORD"));

            LoginPrincipal principal = new LoginPrincipal(
                    result.token(),
                    result.sessionId(),
                    AuthViews.claim(result.token(), "iid"),
                    AuthViews.claim(result.token(), "uid"),
                    account,
                    result.activeDuty(),
                    result.availableDuties());
            return DomainAuthenticationToken.authenticated(principal);
        } catch (ApiException e) {
            // A2：统一失败文案，不泄露账号是否存在、密码是否正确
            throw new BadCredentialsException(e.getMessage(), e);
        }
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return DomainAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
