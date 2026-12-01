package br.com.gustavo.iam.shared.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.OAuthFlow;
import io.swagger.v3.oas.models.security.OAuthFlows;
import io.swagger.v3.oas.models.security.Scopes;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {

        String realmUrl = "http://localhost:8081/realms/treino-java-iam/protocol/openid-connect";

        return new OpenAPI()
                .info(new Info()
                        .title("Treino Java IAM API")
                        .description("API de gerenciamento de identidades e controle de acesso")
                        .version("1.0"))
                .addSecurityItem(new SecurityRequirement()
                        .addList("keycloak", "openid"))
                .components(new Components()
                        .addSecuritySchemes("keycloak",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.OAUTH2)
                                        .flows(new OAuthFlows()
                                                .authorizationCode(new OAuthFlow()
                                                        .authorizationUrl(realmUrl + "/auth")
                                                        .tokenUrl(realmUrl + "/token")
                                                        .scopes(new Scopes()
                                                                .addString("openid", "Autenticacao"))))));
    }
}
