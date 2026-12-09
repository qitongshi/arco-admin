/**
 * 认证桥接装配：把已有的领域认证用例接到 Spring Security。
 *
 * <p>这里只做组合根（composition root）职责：创建零框架领域适配器实例、暴露 AuthApi、
 * 构造 AuthenticationManager。认证规则本身仍在 auth 上下文的用例 / 聚合 / 规约内，
 * 本类不写任何账号密码判定。</p>
 */
package com.ontology.admin.runtime.security;

import com.ontology.admin.auth.bootstrap.AdapterWiring;
import com.ontology.admin.auth.interfaces.AuthApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;

@Configuration
public class AuthBridgeConfig {

    /** 领域适配器的组合根；生产环境把各 InMemory* 换成 MyBatis-Plus / Redis / BCrypt 即可 */
    @Bean
    public AdapterWiring authWiring() {
        return new AdapterWiring();
    }

    @Bean
    public AuthApi authApi(AdapterWiring wiring) {
        return wiring.authApi;
    }

    @Bean
    public AuthenticationManager authenticationManager(DomainAuthenticationProvider provider) {
        return new ProviderManager(provider);
    }
}
