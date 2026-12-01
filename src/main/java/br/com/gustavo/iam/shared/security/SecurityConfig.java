package br.com.gustavo.iam.shared.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;

import java.util.List;

@Configuration
public class SecurityConfig {

    @Bean
    public OAuth2TokenValidator<Jwt> mfaValidator() {
        return new JwtClaimValidator<Object>("amr", amr ->
                amr instanceof List<?> methods
                        && methods.contains("pwd")
                        && methods.contains("otp"));
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(
                new KeycloakRealmRoleConverter());

        return converter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationConverter jwtAuthenticationConverter
    ) throws Exception {

        http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v3/api-docs/**"
                        )
                        .permitAll()

                        .requestMatchers(HttpMethod.GET, "/usuarios/me")
                        .authenticated()

                        .requestMatchers(HttpMethod.POST, "/acessos/verificar")
                        .authenticated()

                        .requestMatchers(HttpMethod.GET, "/usuarios")
                        .hasAnyRole("GESTOR", "ADMIN")

                        .requestMatchers(HttpMethod.GET, "/usuarios/{email}")
                        .hasAnyRole("GESTOR", "ADMIN")

                        .requestMatchers(HttpMethod.POST, "/usuarios")
                        .hasRole("ADMIN")

                        .requestMatchers(
                                HttpMethod.PATCH,
                                "/usuarios/{email}/bloquear",
                                "/usuarios/{email}/ativar",
                                "/usuarios/{email}/marcar-pendente"
                        )
                        .hasRole("ADMIN")

                        .requestMatchers(HttpMethod.GET, "/auditoria/acessos")
                        .hasAnyRole("GESTOR", "ADMIN")

                        .requestMatchers(
                                HttpMethod.GET,
                                "/rbac/roles",
                                "/rbac/permissoes"
                        )
                        .hasAnyRole("GESTOR", "ADMIN")

                        .anyRequest()
                        .denyAll()
                )
                .oauth2ResourceServer(oauth2 ->
                        oauth2.jwt(jwt ->
                                jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)));

        return http.build();
    }
}