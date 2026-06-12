## Context

O `pom.xml` foi editado de forma incorreta, resultando em XML malformado e artifact IDs inválidos. O Maven não consegue parsear o arquivo, impedindo qualquer operação de build ou resolução de dependências.

## Goals / Non-Goals

**Goals:**
- Produzir um `pom.xml` sintaticamente válido e parseable pelo Maven
- Garantir que todas as dependências declaradas existam nos repositórios Maven
- Eliminar duplicatas de dependências

**Non-Goals:**
- Adicionar novas dependências ou funcionalidades
- Alterar versões do Spring Boot ou Java
- Refatorar a estrutura do projeto

## Decisions

### Estrutura de dependências: bloco único
A correção consolida todas as dependências em um único bloco `<dependencies>`, eliminando o aninhamento inválido. Não há razão técnica para múltiplos blocos no nível de projeto.

### Mapeamento de artifact IDs corrigidos

| Declarado (inválido) | Correto | Justificativa |
|---|---|---|
| `spring-boot-starter-session-jdbc` | `spring-session-jdbc` | O starter correto para Spring Session com JDBC |
| `spring-boot-starter-security-oauth2-client` | `spring-boot-starter-oauth2-client` | Nomenclatura correta do starter OAuth2 |
| `spring-boot-starter-data-jpa-test` | removido | Não existe; testes JPA usam `spring-boot-starter-test` |
| `spring-boot-starter-security-oauth2-client-test` | removido | Não existe no ecossistema Spring Boot |
| `spring-boot-starter-security-test` | `spring-security-test` (groupId: `org.springframework.security`) | Artifact correto para testes de segurança |
| `spring-boot-starter-webmvc-test` | removido | Não existe; testes MVC usam `spring-boot-starter-test` |

### Dependência de teste unificada
`spring-boot-starter-test` cobre JUnit, Mockito, MockMvc e integração Spring — substitui os starters de teste inválidos.

## Risks / Trade-offs

- **Risco baixo**: Mudança puramente corretiva; o comportamento em runtime não muda
- `spring-session-jdbc` requer tabelas de sessão no banco de dados — se não existirem, a aplicação falhará ao iniciar. Isso já seria o caso com o nome errado, então não é regressão nova.