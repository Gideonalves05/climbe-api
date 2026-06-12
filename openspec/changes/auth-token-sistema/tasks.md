## 1. Dependências e Configuração

- [x] 1.1 Adicionar `jjwt-api`, `jjwt-impl` e `jjwt-jackson` (versão 0.12.x) ao `pom.xml`
- [x] 1.2 Adicionar `spring-boot-starter-validation` ao `pom.xml` para validação de DTOs
- [x] 1.3 Configurar `jwt.secret=${JWT_SECRET:climbe-secret-dev}` e `jwt.expiration=86400000` em `application.properties`
- [x] 1.4 Criar pacotes `com.climbe.api.security`, `com.climbe.api.config`, `com.climbe.api.controller`, `com.climbe.api.dto`, `com.climbe.api.repository`

## 2. Modelo e Repositórios

- [x] 2.1 Adicionar campo `senhaHash` (VARCHAR 60) à entidade `Empresa`
- [x] 2.2 Criar `UsuarioRepository` (JpaRepository por `Usuario`, busca por email)
- [x] 2.3 Criar `EmpresaRepository` (JpaRepository por `Empresa`, busca por email)
- [x] 2.4 Criar `CargoRepository` (JpaRepository por `Cargo`, busca por nomeCargo)

## 3. DTOs de Autenticação

- [x] 3.1 Criar `LoginRequest` (campos `email` e `senha`, com validação `@NotBlank`)
- [x] 3.2 Criar `LoginResponse` (campos `token`, `tipo`, `nome` ou `razaoSocial`)

## 4. Serviço JWT

- [x] 4.1 Criar `JwtTokenService` com método `gerarToken(Authentication auth, String tipo)` — gera JWT com claims padronizadas
- [x] 4.2 Implementar `validarToken(String token)` — valida assinatura e expiração, retorna boolean
- [x] 4.3 Implementar `extrairEmail(String token)` e `extrairTipo(String token)` — parsing de claims
- [x] 4.4 Injetar `jwt.secret` e `jwt.expiration` via `@Value`

## 5. UserDetailsService

- [x] 5.1 Criar `UsuarioDetailsService` implementando `UserDetailsService` — carrega `Usuario` por email, mapeia `Cargo` para role (`ADMIN` ou `FUNCIONARIO`), adiciona `Permissao` como authorities
- [x] 5.2 Criar `EmpresaDetailsService` implementando `UserDetailsService` — carrega `Empresa` por email, role fixo `EMPRESA`
- [x] 5.3 Criar `UsuarioPrincipal` (wrapper de `Usuario` implementando `UserDetails`)
- [x] 5.4 Criar `EmpresaPrincipal` (wrapper de `Empresa` implementando `UserDetails`)

## 6. Filtro JWT

- [x] 6.1 Criar `JwtAuthenticationFilter` estendendo `OncePerRequestFilter`
- [x] 6.2 Implementar extração do token do header `Authorization: Bearer <token>`
- [x] 6.3 Validar token e extrair claim `tipo` para decidir qual `UserDetailsService` usar
- [x] 6.4 Popular `SecurityContextHolder` com `UsernamePasswordAuthenticationToken` se token válido

## 7. Configuração de Segurança

- [x] 7.1 Criar `SecurityConfig` com bean `SecurityFilterChain`
- [x] 7.2 Configurar `csrf().disable()` e `sessionManagement(STATELESS)`
- [x] 7.3 Definir rotas públicas: `/auth/**`, `/swagger-ui/**`, `/v3/api-docs/**`
- [x] 7.4 Todas as demais rotas exigem `authenticated()`
- [x] 7.5 Registrar `JwtAuthenticationFilter` antes do `UsernamePasswordAuthenticationFilter`
- [x] 7.6 Configurar `AuthenticationEntryPoint` retornando JSON `401` (sem redirect HTML)
- [x] 7.7 Configurar `AccessDeniedHandler` retornando JSON `403`
- [x] 7.8 Criar dois `AuthenticationManager` bean: `usuarioAuthManager` e `empresaAuthManager`

## 8. Controller de Autenticação

- [x] 8.1 Criar `AuthController` com `POST /auth/login` — autentica via `usuarioAuthManager`, retorna `LoginResponse` com JWT
- [x] 8.2 Criar `POST /auth/empresa/login` — autentica via `empresaAuthManager`, retorna `LoginResponse` com JWT
- [x] 8.3 Injetar `JwtTokenService` e os dois `AuthenticationManager`

## 9. Seed de Administradores

- [x] 9.1 Criar `DataSeeder` (`@Component` implementando `CommandLineRunner`)
- [x] 9.2 Ler emails e senhas dos dois admins de `application.properties` (`admin1.email`, `admin1.senha`, `admin2.email`, `admin2.senha`)
- [x] 9.3 Verificar se cargo `ADM` existe — criar se não existir
- [x] 9.4 Verificar se cada admin existe por email — criar com cargo `ADM`, senhaHash BCrypt e `situacao = "ATIVO"` apenas se não existir

## 10. Testes e Verificação

- [ ] 10.1 Testar `POST /auth/login` com credenciais de admin via Swagger UI — confirmar retorno de JWT
- [ ] 10.2 Testar `POST /auth/empresa/login` com empresa cadastrada — confirmar retorno de JWT
- [ ] 10.3 Testar acesso a endpoint protegido com token válido — confirmar `200 OK`
- [ ] 10.4 Testar acesso a endpoint protegido sem token — confirmar JSON `401`
- [ ] 10.5 Testar acesso com token de empresa a rota de funcionário — confirmar JSON `403`
