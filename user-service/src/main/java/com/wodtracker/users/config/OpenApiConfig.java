package com.wodtracker.users.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger UI ({@code /swagger-ui.html}, or {@code /swagger/user-service/swagger-ui.html} through Nginx) with the Bearer
 * JWT scheme applied to every operation by default.
 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

    public static final String BEARER_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI userServiceOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("crossfit · user-service")
                        .version("1.0.0")
                        .description("Registro, inicio de sesión (emisión de JWT), perfil y gestión de usuarios. "
                                + "Obtén un token con POST /api/auth/login y pulsa «Authorize»."))
                .components(new Components().addSecuritySchemes(BEARER_SCHEME, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME))
                // Same origin as the page: through Nginx "Try it out" uses its normal /api routing.
                .servers(List.of(new Server().url("/").description("Mismo origen")));
    }
}
