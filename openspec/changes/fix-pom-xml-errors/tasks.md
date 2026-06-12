## 1. Corrigir estrutura XML

- [x] 1.1 Remover o `>` duplicado da tag `<dependencies>` na linha 32 (`<dependencies>>` → `<dependencies>`)
- [x] 1.2 Remover o bloco `<dependencies>` aninhado inválido (linha 62) e sua tag de fechamento correspondente

## 2. Corrigir dependências duplicadas e artifact IDs inválidos

- [x] 2.1 Remover a entrada duplicada de `spring-boot-starter-data-jpa`
- [x] 2.2 Substituir `spring-boot-starter-session-jdbc` por `spring-session-jdbc`
- [x] 2.3 Substituir `spring-boot-starter-security-oauth2-client` por `spring-boot-starter-oauth2-client`
- [x] 2.4 Remover `spring-boot-starter-data-jpa-test` (coberto por `spring-boot-starter-test`)
- [x] 2.5 Remover `spring-boot-starter-security-oauth2-client-test` (não existe)
- [x] 2.6 Substituir `spring-boot-starter-security-test` por `spring-security-test` com groupId `org.springframework.security`
- [x] 2.7 Remover `spring-boot-starter-webmvc-test` (coberto por `spring-boot-starter-test`)
- [x] 2.8 Garantir que `spring-boot-starter-test` esteja presente com escopo `test`

## 3. Validar

- [x] 3.1 Executar `./mvnw validate` e confirmar ausência de erros de XML
- [x] 3.2 Executar `./mvnw dependency:resolve` e confirmar que todas as dependências são resolvidas