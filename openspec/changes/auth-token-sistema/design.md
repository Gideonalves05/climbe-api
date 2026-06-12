## Context

O projeto usa Spring Boot 4.0.6 + Spring Security + Spring OAuth2 Client. As entidades `Usuario` (com `Cargo` e `Permissao`) e `Empresa` já existem no modelo JPA. Não há nenhum controller, service ou repositório implementado ainda. A segurança precisa ser stateless (JWT) para suportar uma eventual separação frontend/backend. Dois tipos de principal precisam coexistir na mesma aplicação: funcionários internos (Climbe) e empresas clientes externas.

## Goals / Non-Goals

**Goals:**
- Autenticação stateless via JWT para dois tipos de principal: `Usuario` e `Empresa`
- Três perfis de acesso: `ADMIN` (devs + executivos), `FUNCIONARIO` (demais cargos), `EMPRESA` (clientes)
- Filtro JWT integrado ao pipeline do Spring Security
- Endpoints `POST /auth/login` e `POST /auth/empresa/login`
- Seed de criação dos dois admins iniciais (via `CommandLineRunner` ou `data.sql`)

**Non-Goals:**
- Refresh token com rotação (pode ser adicionado depois)
- OAuth2 social login (Google, etc.) — o `oauth2-client` já presente no classpath não será usado nesta etapa
- Reset de senha / fluxo de e-mail
- Cadastro público de usuários — todos os cadastros são feitos por admins

## Decisions

**D1 — JWT com JJWT, sem OAuth2 Resource Server**

Usar `io.jsonwebtoken:jjwt` diretamente em vez de `spring-boot-starter-oauth2-resource-server`. Motivo: o resource server exige configuração de JWKS ou servidor de autorização externo, desnecessário para um sistema interno. O JJWT dá controle total sobre claims e validação com menos overhead de configuração.

Alternativa considerada: `spring-security-oauth2-resource-server` com chave simétrica — descartado por adicionar complexidade sem benefício neste estágio.

**D2 — Dois UserDetailsService registrados como beans com qualificadores**

`UsuarioDetailsService` (carrega `Usuario` por email) e `EmpresaDetailsService` (carrega `Empresa` por email) são beans distintos. A `SecurityFilterChain` usa dois `AuthenticationManager` separados — um por endpoint de login — para evitar ambiguidade de lookup.

Alternativa considerada: um único principal genérico com flag de tipo — descartado porque mistura concerns e complica a extração de claims.

**D3 — Claims JWT diferenciados por tipo de principal**

O token JWT inclui a claim `tipo` (`USUARIO` ou `EMPRESA`) além de `sub` (email), `roles` e `id`. O filtro JWT usa `tipo` para decidir qual `UserDetailsService` carregar ao validar a requisição.

**D4 — Roles mapeadas a partir de Cargo + Permissao**

Para `Usuario`: o role principal é derivado do `Cargo` (`ADMIN` se cargo for "ADM" ou "CEO"/"CMO"/"CSO", caso contrário `FUNCIONARIO`). Permissões adicionais vêm da lista `Permissao`. Para `Empresa`: role fixo `EMPRESA`.

**D5 — Configuração SecurityFilterChain em `SecurityConfig`**

Rotas `/auth/**` são públicas. Todas as outras exigem autenticação. O `JwtAuthenticationFilter` é inserido antes do `UsernamePasswordAuthenticationFilter`.

## Risks / Trade-offs

- **Segredo JWT em application.properties** → Risco de vazar em repositório. Mitigação: usar variável de ambiente (`${JWT_SECRET}`) e adicionar ao `.gitignore` o arquivo com valores reais.
- **Dois AuthenticationManagers** → Pode confundir ao debugar. Mitigação: nomear os beans claramente (`usuarioAuthManager`, `empresaAuthManager`).
- **Sem refresh token** → Token expira e força novo login. Aceitável para MVP; adicionar refresh em iteração futura.
- **Cargo como string para determinar ADMIN** → Acoplamento ao dado em banco. Mitigação: seed define os cargos com nomes fixos e documentados.

## Migration Plan

1. Adicionar dependências JJWT no `pom.xml`
2. Criar pacotes `security/` e `config/`
3. Implementar `JwtTokenService`, `UsuarioDetailsService`, `EmpresaDetailsService`
4. Implementar `JwtAuthenticationFilter`
5. Configurar `SecurityConfig` com `SecurityFilterChain`
6. Criar `AuthController` com os dois endpoints de login
7. Criar DTOs de request/response para login
8. Criar `UsuarioRepository` e `EmpresaRepository`
9. Adicionar seed de admins iniciais
10. Configurar `jwt.secret` e `jwt.expiration` no `application.properties`
11. Testar fluxo completo: login → token → acesso a endpoint protegido

Rollback: não há estado persistido pelo sistema de auth — reverter é apenas remover os novos arquivos e restaurar a ausência de `SecurityFilterChain` customizada.

## Open Questions

- Os cargos "ADMIN" serão identificados por nome específico no banco (ex: "ADM", "CEO") ou por uma flag booleana na entidade `Cargo`? → Decisão necessária antes do seed.
- A `Empresa` cliente faz login com o email da própria empresa ou do representante? → Assumindo email da empresa (`Empresa.email`) por ora.