package com.studysprint.ai.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI studySprintOpenAPI() {
        final String cookieScheme = "cookieAuth";
        final String bearerScheme = "bearerAuth";
        return new OpenAPI()
                .info(new Info()
                        .title("StudySprint AI API")
                        .version("v1")
                        .description("REST API for StudySprint AI — personalized AI-powered study planning platform. "
                                + "Browser clients authenticate with HttpOnly JWT cookie + X-XSRF-TOKEN header.")
                        .contact(new Contact().name("StudySprint AI Team")))
                .addSecurityItem(new SecurityRequirement().addList(cookieScheme).addList(bearerScheme))
                .components(new Components()
                        .addSecuritySchemes(cookieScheme, new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.COOKIE)
                                .name("STUDYSPRINT_TOKEN"))
                        .addSecuritySchemes(bearerScheme, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
