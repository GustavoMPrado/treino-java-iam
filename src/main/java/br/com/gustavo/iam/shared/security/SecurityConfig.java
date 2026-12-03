package br.com.gustavo.iam.shared.security;

import br.com.gustavo.iam.identidade.application.port.in.UsuarioAutenticadoUseCase;
import br.com.gustavo.iam.identidade.domain.StatusUsuario;
import br.com.gustavo.iam.identidade.domain.Usuario;
import br.com.gustavo.iam.shared.exception.IdentidadeAutenticadaInvalidaException;
import br.com.gustavo.iam.shared.exception.UsuarioNaoEncontradoException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationManagers;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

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

    private AuthorizationManager<RequestAuthorizationContext> identidadeAtiva(
            UsuarioAutenticadoUseCase usuarioAutenticadoUseCase) {

        return (authentication, context) -> {
            if (!(authentication.get() instanceof JwtAuthenticationToken jwt)
                    || !jwt.isAuthenticated()) {
                return new AuthorizationDecision(false);
            }

            try {
                Usuario usuario =
                        usuarioAutenticadoUseCase.resolverUsuarioAutenticado();

                return new AuthorizationDecision(
                        usuario != null
                                && usuario.getStatus() == StatusUsuario.ATIVO
                );
            } catch (IdentidadeAutenticadaInvalidaException |
                     UsuarioNaoEncontradoException exception) {
                return new AuthorizationDecision(false);
            }
        };
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationConverter jwtAuthenticationConverter,
            UsuarioAutenticadoUseCase usuarioAutenticadoUseCase
    ) throws Exception {

        var ativo = identidadeAtiva(usuarioAutenticadoUseCase);

        var gestorOuAdmin = AuthorizationManagers.allOf(
                AuthorityAuthorizationManager
                        .<RequestAuthorizationContext>hasAnyRole("GESTOR", "ADMIN"),
                ativo
        );

        var admin = AuthorizationManagers.allOf(
                AuthorityAuthorizationManager
                        .<RequestAuthorizationContext>hasRole("ADMIN"),
                ativo
        );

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
                        .access(ativo)

                        .requestMatchers(HttpMethod.GET, "/usuarios")
                        .access(gestorOuAdmin)

                        .requestMatchers(HttpMethod.GET, "/usuarios/{email}")
                        .access(gestorOuAdmin)

                        .requestMatchers(HttpMethod.POST, "/usuarios")
                        .access(admin)

                        .requestMatchers(
                                HttpMethod.PATCH,
                                "/usuarios/{email}/bloquear",
                                "/usuarios/{email}/ativar",
                                "/usuarios/{email}/marcar-pendente"
                        )
                        .access(admin)

                        .requestMatchers(HttpMethod.GET, "/auditoria/acessos")
                        .access(gestorOuAdmin)

                        .requestMatchers(
                                HttpMethod.GET,
                                "/rbac/roles",
                                "/rbac/permissoes"
                        )
                        .access(gestorOuAdmin)

                        .anyRequest()
                        .denyAll()
                )
                .oauth2ResourceServer(oauth2 ->
                        oauth2.jwt(jwt ->
                                jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)));

        return http.build();
    }
}