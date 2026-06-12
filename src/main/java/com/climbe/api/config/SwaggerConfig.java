package com.climbe.api.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI climbeOpenAPI() {
        return new OpenAPI()
            .info(new Info()
                .title("Climbe API")
                .description("Sistema de gestão operacional Climbe")
                .version("1.0.0"))
            .addSecurityItem(new SecurityRequirement().addList("Bearer"))
            .components(new Components()
                .addSecuritySchemes("Bearer", new SecurityScheme()
                    .name("Bearer")
                    .type(SecurityScheme.Type.HTTP)
                    .scheme("bearer")
                    .bearerFormat("JWT")
                    .description("Insira o token JWT obtido em /auth/login")));
    }

    @Bean
    public GroupedOpenApi autenticacaoGroup() {
        return GroupedOpenApi.builder()
            .group("autenticacao")
            .displayName("Autenticação")
            .pathsToMatch("/auth/**")
            .build();
    }

    @Bean
    public GroupedOpenApi topico1Group() {
        return GroupedOpenApi.builder()
            .group("topico-1")
            .displayName("Tópico 1 — Captação do Contratante")
            .pathsToMatch("/captacao/**", "/propostas/**", "/reunioes/**")
            .build();
    }

    @Bean
    public GroupedOpenApi topico2Group() {
        return GroupedOpenApi.builder()
            .group("topico-2")
            .displayName("Tópico 2 — Aprovação da Proposta Comercial")
            .pathsToMatch("/aprovacoes/**")
            .build();
    }

    @Bean
    public GroupedOpenApi topico3Group() {
        return GroupedOpenApi.builder()
            .group("topico-3")
            .displayName("Tópico 3 — Criação do Contrato")
            .pathsToMatch("/contratos/**")
            .build();
    }

    @Bean
    public GroupedOpenApi topico4Group() {
        return GroupedOpenApi.builder()
            .group("topico-4")
            .displayName("Tópico 4 — Documentação da Empresa Contratante")
            .pathsToMatch("/documentos/**")
            .build();
    }

    @Bean
    public GroupedOpenApi topico5Group() {
        return GroupedOpenApi.builder()
            .group("topico-5")
            .displayName("Tópico 5 — Cadastro da Empresa no Sistema")
            .pathsToMatch("/empresas/**")
            .build();
    }

    @Bean
    public GroupedOpenApi topico6Group() {
        return GroupedOpenApi.builder()
            .group("topico-6")
            .displayName("Tópico 6 — Seleção e Configuração do Elenco")
            .pathsToMatch("/elenco/**", "/planilhas/**")
            .build();
    }

    @Bean
    public GroupedOpenApi topico7Group() {
        return GroupedOpenApi.builder()
            .group("topico-7")
            .displayName("Tópico 7 — Execução e Acompanhamento")
            .pathsToMatch("/execucao/**", "/tarefas/**", "/notificacoes/**")
            .build();
    }

    @Bean
    public GroupedOpenApi topico8Group() {
        return GroupedOpenApi.builder()
            .group("topico-8")
            .displayName("Tópico 8 — Relatório e Encerramento")
            .pathsToMatch("/relatorios/**")
            .build();
    }
}
