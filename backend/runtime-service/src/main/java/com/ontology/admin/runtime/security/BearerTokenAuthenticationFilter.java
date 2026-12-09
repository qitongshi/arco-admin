/**
 * 请求鉴权过滤器：把 Bearer token 转换成已认证的安全上下文。
 *
 * <p>token 只用于定位 sessionId；每次请求都会触发领域层的会话有效性复核（A14），
 * 包括身份状态、成员状态与权限版本。任何解析或复核失败都不写 SecurityContext，
 * 由后续授权决策统一返回 401，不向客户端泄露失败细节。</p>
 */
package com.ontology.admin.runtime.security;

import com.ontology.admin.auth.bootstrap.AdapterWiring;
import com.ontology.admin.auth.domain.model.session.SessionId;
import com.ontology.admin.auth.domain.model.session.SessionState;
import com.ontology.admin.auth.interfaces.AuthApi;
import com.ontology.admin.auth.interfaces.AuthDtos;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class BearerTokenAuthenticationFilter extends OncePerRequestFilter {

    private final AuthApi authApi;
    private final AdapterWiring wiring;

    public BearerTokenAuthenticationFilter(AuthApi authApi, AdapterWiring wiring) {
        this.authApi = authApi;
        this.wiring = wiring;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return "OPTIONS".equalsIgnoreCase(request.getMethod())
                || path.equals("/api/v1/auth/login")
                || path.equals("/api/v1/health");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = header.substring(7).trim();
            if (!token.isEmpty()) {
                try {
                    String sessionId = AuthViews.claim(token, "sid");
                    if (sessionId != null) {
                        // A14：每次请求复核服务端会话态，权限变更即时生效
                        authApi.assertSession(new AuthDtos.AssertSessionRequest(sessionId));

                        SessionState session = wiring.sessionRepo
                                .findById(new SessionId(sessionId))
                                .orElseThrow(() -> new IllegalStateException("会话不存在"));

                        String identityId = session.identityId().value();
                        List<String> duties = wiring.dutyPort.dutiesOf(identityId).stream()
                                .map(d -> d.duty().name())
                                .distinct()
                                .toList();
                        LoginPrincipal principal = new LoginPrincipal(
                                token, sessionId, identityId, session.userId().value(),
                                null,
                                session.activeDuty() == null ? null : session.activeDuty().duty().name(),
                                duties);

                        var auth = new UsernamePasswordAuthenticationToken(
                                principal, null,
                                List.of(new SimpleGrantedAuthority("ROLE_USER")));
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    }
                } catch (RuntimeException e) {
                    // 统一不写上下文；后续授权决策按未认证返回 401
                    SecurityContextHolder.clearContext();
                }
            }
        }
        chain.doFilter(request, response);
    }
}
