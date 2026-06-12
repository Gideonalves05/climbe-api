## Why

O arquivo `pom.xml` contém erros estruturais de XML e artifact IDs inválidos que impedem o build do projeto. A correção é necessária para que o Maven consiga parsear e resolver as dependências corretamente.

## What Changes

- Corrigir o caractere duplicado `>>` na abertura da tag `<dependencies>` (linha 32)
- Remover o bloco `<dependencies>` aninhado inválido (linha 62) — todas as dependências ficam em um único bloco
- Remover a dependência duplicada `spring-boot-starter-data-jpa`
- Corrigir artifact IDs inexistentes:
  - `spring-boot-starter-session-jdbc` → `spring-session-jdbc`
  - `spring-boot-starter-security-oauth2-client` → `spring-boot-starter-oauth2-client`
  - `spring-boot-starter-data-jpa-test` → removido (coberto por `spring-boot-starter-test`)
  - `spring-boot-starter-security-oauth2-client-test` → removido (não existe)
  - `spring-boot-starter-security-test` → `spring-security-test` (groupId: `org.springframework.security`)
  - `spring-boot-starter-webmvc-test` → removido (coberto por `spring-boot-starter-test`)
- Garantir que `spring-boot-starter-test` esteja presente no escopo `test`

## Capabilities

### New Capabilities

Nenhuma nova capability — esta mudança é puramente corretiva.

### Modified Capabilities

Nenhuma mudança de requisitos — apenas correção de configuração de build.

## Impact

- `pom.xml`: único arquivo modificado
- Nenhuma alteração de API, código-fonte ou comportamento em runtime
- Resolução de dependências do Maven será corrigida, desbloqueando build e testes